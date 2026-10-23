package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import br.dev.gfmachado.nexopublico.core.rule.EnderecoIp;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Limite de requisições por IP em /api/** (balde de fichas): cada IP tem até {@code rajada} fichas, que se
 * recompõem a {@code porMinuto} por minuto; sem ficha, a resposta é 429 com Retry-After. Em memória, por
 * instância: suficiente para uma aplicação de portfólio com uma instância.
 *
 * O IP de cada requisição vem de uma de três origens:
 *   1. servidor do site: as páginas chamam a API a partir de um único IP. Com a senha de InternoProperties em
 *      {@value #CABECALHO_INTERNO}, vale o IP do visitante informado em {@value #CABECALHO_VISITANTE}, e cada
 *      visitante tem o próprio balde. Sem esse cabeçalho (consultas compartilhadas, guardadas em cache pelo
 *      site), não há limite. Senha errada: 401.
 *   2. proxy reverso: o cabeçalho de {@link LimiteProperties#cabecalhoIp()}, quando configurado.
 *   3. conexão direta: o IP da conexão.
 * IPv6 conta por prefixo /64 (ver EnderecoIp). A rota é decidida pelo caminho decodificado (ver
 * CaminhoRequisicao). Uma senha interna errada gasta uma ficha do IP de origem antes do 401.
 * Um cliente comum não consegue escolher o próprio IP: sem a senha, {@value #CABECALHO_VISITANTE} é ignorado.
 * A senha é conferida aqui, sem passar pelo Spring Security, porque o hash de senha dele (bcrypt) custaria
 * dezenas de milissegundos em cada chamada das páginas.
 *
 * Chave de API pessoal (X-Nexo-Chave, spec C3): o filtro da apresentação que a valida (ChaveApiFilter) roda antes
 * e deixa na requisição o id da chave ({@value #ATRIBUTO_CHAVE}) ou a marca de chave recusada
 * ({@value #ATRIBUTO_CHAVE_RECUSADA}). Com chave válida, o balde é o da chave (chave:id), com o limite próprio dela;
 * o cliente dos limites por cliente (downloads) também passa a ser a chave. Chave recusada: gasta uma ficha do IP
 * de origem e responde 401.
 *
 * A cada hora, o log recebe os totais de requisições e de recusas (ver ResumoPorHora), sem nenhum IP.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
@EnableConfigurationProperties(LimiteProperties.class)
public class LimiteRequisicoesFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LimiteRequisicoesFilter.class);

    static final String CABECALHO_INTERNO = "X-Nexo-Interno";
    static final String CABECALHO_VISITANTE = "X-Nexo-Visitante";
    /** Atributo da requisição com a chave do cliente (ver EnderecoIp), para limites por cliente nos casos de uso. */
    public static final String ATRIBUTO_CLIENTE = "nexopublico.cliente";
    /** Id (Long) da chave de API válida, posto pelo filtro que a confere. Mesmo nome em presentation/filtro. */
    static final String ATRIBUTO_CHAVE = "nexopublico.chaveApi";
    /** Presente quando a requisição trouxe uma chave de API que não vale. */
    static final String ATRIBUTO_CHAVE_RECUSADA = "nexopublico.chaveApiRecusada";

    private static final int LIMPAR_ACIMA_DE = 10_000;
    private static final int TAMANHO_MAXIMO_IP = 64;
    private static final long INTERVALO_LIMPEZA_NANOS = 1_000_000_000L;

    private final LimiteProperties limite;
    /** SHA-256 da senha interna, ou null sem senha (o cabeçalho interno é sempre recusado). */
    private final byte[] senhaInterna;
    private final ConcurrentHashMap<String, Balde> baldes = new ConcurrentHashMap<>();
    private final AtomicLong ultimaLimpeza = new AtomicLong(System.nanoTime());
    private final ResumoPorHora resumo = new ResumoPorHora(LimiteRequisicoesFilter::registrarResumo);

    public LimiteRequisicoesFilter(LimiteProperties limite, InternoProperties interno) {
        this.limite = limite;
        this.senhaInterna = interno.senha() == null || interno.senha().isBlank() ? null : sha256(interno.senha());
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !limite.habilitado() || !CaminhoRequisicao.daApi(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getAttribute(ATRIBUTO_CHAVE_RECUSADA) != null) {
            if (!consumir(ipDeOrigem(request), false, response)) return;
            responder(response, HttpStatus.UNAUTHORIZED, """
                    {"title":"Chave de API inválida","status":401,"detail":"A chave enviada em X-Nexo-Chave não existe ou foi revogada."}""");
            return;
        }
        if (request.getAttribute(ATRIBUTO_CHAVE) instanceof Long id) {
            String cliente = "chave:" + id;
            if (!consumir(cliente, "Esta chave de API", false, limite.porMinutoChave(), limite.rajadaChave(), response)) return;
            request.setAttribute(ATRIBUTO_CLIENTE, cliente);
            chain.doFilter(request, response);
            return;
        }

        String ip;
        boolean site = false;
        String credencial = request.getHeader(CABECALHO_INTERNO);
        if (credencial != null) {
            if (!internoValido(credencial)) {
                // A tentativa gasta uma ficha de quem a fez: adivinhar a senha fica sujeito ao mesmo limite.
                if (!consumir(ipDeOrigem(request), false, response)) return;
                responder(response, HttpStatus.UNAUTHORIZED, """
                        {"title":"Credencial inválida","status":401,"detail":"A credencial interna não confere."}""");
                return;
            }
            ip = cabecalho(request, CABECALHO_VISITANTE);
            site = true;
            if (ip == null) {
                chain.doFilter(request, response);
                return;
            }
        } else {
            ip = ipDeOrigem(request);
        }

        if (!consumir(ip, site, response)) return;
        request.setAttribute(ATRIBUTO_CLIENTE, EnderecoIp.chave(ip));
        chain.doFilter(request, response);
    }

    /** IP de quem fez a requisição: o do proxy reverso, se configurado; senão, o da conexão. */
    private String ipDeOrigem(HttpServletRequest request) {
        String ip = limite.cabecalhoIp().isBlank() ? null : cabecalho(request, limite.cabecalhoIp());
        return ip != null ? ip : request.getRemoteAddr();
    }

    /**
     * Gasta uma ficha do balde do IP; sem ficha, responde 429 e devolve false.
     * @param site Se a requisição veio do servidor do site em nome de um visitante (só para o resumo por hora).
     */
    private boolean consumir(String ip, boolean site, HttpServletResponse response) throws IOException {
        return consumir(EnderecoIp.chave(ip), "Este endereço IP", site, limite.porMinuto(), limite.rajada(), response);
    }

    /** Gasta uma ficha do balde {@code chave} com o ritmo e a capacidade dados; sem ficha, responde 429. */
    private boolean consumir(String chave, String quem, boolean site, int porMinuto, int rajada, HttpServletResponse response)
            throws IOException {
        long agora = System.nanoTime();
        limparSeNecessario(agora);

        Balde balde = baldes.computeIfAbsent(chave, k -> new Balde(rajada, porMinuto, agora));
        long esperarSegundos = balde.consumir(agora);
        resumo.registrar(System.currentTimeMillis(), chave, site, esperarSegundos > 0);
        if (esperarSegundos == 0) return true;
        response.setHeader("Retry-After", String.valueOf(esperarSegundos));
        responder(response, HttpStatus.TOO_MANY_REQUESTS, """
                {"title":"Limite de requisições atingido","status":429,"limite":"requisicoes","detail":"%s passou de %d requisições por minuto à API (até %d seguidas). O cabeçalho Retry-After informa quantos segundos esperar."}"""
                .formatted(quem, porMinuto, rajada));
        return false;
    }

    private static void registrarResumo(ResumoPorHora.Resumo r) {
        log.info("Limite de requisições: hora={} requisicoes_site={} requisicoes_diretas={} enderecos={}{} "
                        + "recusadas_site={} recusadas_diretas={} enderecos_recusados={}",
                r.inicio(), r.requisicoesSite(), r.requisicoesDiretas(), r.enderecos(), r.enderecosCortados() ? "+" : "",
                r.recusadasSite(), r.recusadasDiretas(), r.enderecosRecusados());
    }

    /**
     * Acima de LIMPAR_ACIMA_DE baldes, remove os cheios (IPs que não voltaram). No máximo uma vez por segundo:
     * a remoção percorre o mapa inteiro, e fazê-la a cada requisição seria caro justamente sob muitos IPs.
     */
    private void limparSeNecessario(long agora) {
        if (baldes.size() <= LIMPAR_ACIMA_DE) return;
        long ultima = ultimaLimpeza.get();
        if (agora - ultima < INTERVALO_LIMPEZA_NANOS || !ultimaLimpeza.compareAndSet(ultima, agora)) return;
        baldes.values().removeIf(b -> b.cheio(agora));
    }

    private static void responder(HttpServletResponse response, HttpStatus status, String corpo) throws IOException {
        response.setStatus(status.value());
        response.setHeader("Cache-Control", "no-store");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(corpo);
    }

    /** Valor do cabeçalho sem espaços nas pontas, cortado no tamanho de um IP; null se ausente ou vazio. */
    private static String cabecalho(HttpServletRequest request, String nome) {
        String valor = request.getHeader(nome);
        if (valor == null || valor.isBlank()) return null;
        valor = valor.strip();
        return valor.length() > TAMANHO_MAXIMO_IP ? valor.substring(0, TAMANHO_MAXIMO_IP) : valor;
    }

    /** Compara os hashes, em tempo constante, para o tempo de resposta não revelar a senha. */
    private boolean internoValido(String credencial) {
        return senhaInterna != null && MessageDigest.isEqual(senhaInterna, sha256(credencial));
    }

    private static byte[] sha256(String texto) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Balde de fichas de um IP ou de uma chave de API. */
    static final class Balde {
        private final int rajada;
        private final int porMinuto;
        private double fichas;
        private long atualizadoEm;

        Balde(int rajada, int porMinuto, long agora) {
            this.rajada = rajada;
            this.porMinuto = porMinuto;
            this.fichas = rajada;
            this.atualizadoEm = agora;
        }

        /** @return 0 se consumiu uma ficha; senão, segundos até haver uma. */
        synchronized long consumir(long agora) {
            recompor(agora);
            if (fichas >= 1) {
                fichas -= 1;
                return 0;
            }
            double porSegundo = porMinuto / 60.0;
            return Math.max(1, (long) Math.ceil((1 - fichas) / porSegundo));
        }

        synchronized boolean cheio(long agora) {
            recompor(agora);
            return fichas >= rajada;
        }

        private void recompor(long agora) {
            double segundos = (agora - atualizadoEm) / 1e9;
            fichas = Math.min(rajada, fichas + segundos * porMinuto / 60.0);
            atualizadoEm = agora;
        }
    }
}
