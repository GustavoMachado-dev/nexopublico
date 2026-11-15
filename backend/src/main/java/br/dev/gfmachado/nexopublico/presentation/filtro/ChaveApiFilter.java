package br.dev.gfmachado.nexopublico.presentation.filtro;

import br.dev.gfmachado.nexopublico.application.service.ChavesApiService;
import br.dev.gfmachado.nexopublico.application.service.ContadorUsoChave;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Confere a chave de API pessoal enviada em {@value #CABECALHO} (spec C3) e deixa o resultado na requisição, para o
 * limite de requisições (infrastructure/seguranca/LimiteRequisicoesFilter, que roda logo depois) escolher o balde.
 * Fica na apresentação porque precisa da aplicação; os dois filtros combinam só pelos nomes dos atributos.
 * Sem o cabeçalho, nada muda. Só existe com as contas ligadas.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(name = "nexopublico.contas.habilitado", havingValue = "true")
public class ChaveApiFilter extends OncePerRequestFilter {

    public static final String CABECALHO = "X-Nexo-Chave";
    static final String ATRIBUTO_CHAVE = "nexopublico.chaveApi";
    static final String ATRIBUTO_CHAVE_RECUSADA = "nexopublico.chaveApiRecusada";

    private final ChavesApiService chaves;
    private final ContadorUsoChave uso;

    public ChaveApiFilter(ChavesApiService chaves, ContadorUsoChave uso) {
        this.chaves = chaves;
        this.uso = uso;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getHeader(CABECALHO) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        chaves.validar(request.getHeader(CABECALHO).strip()).ifPresentOrElse(
                id -> {
                    request.setAttribute(ATRIBUTO_CHAVE, id);
                    uso.registrar(id);
                },
                () -> request.setAttribute(ATRIBUTO_CHAVE_RECUSADA, Boolean.TRUE));
        chain.doFilter(request, response);
    }
}
