package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.CapturaEmails;
import br.dev.gfmachado.nexopublico.IntegracaoTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contas pelas rotas internas, de ponta a ponta, com os e-mails capturados (CapturaEmails). Cada teste usa
 * e-mails e IPs próprios: os limites por e-mail e por IP ficam em memória durante todo o contexto. Nos testes, o
 * intervalo entre dois códigos para o mesmo e-mail é de 1 s (application-test.properties).
 */
class ContasIntegracaoTest extends IntegracaoTest {

    private static final String SENHA = "uma senha longa o bastante";

    @Test
    void cadastroConfirmadoAbreSessao() throws Exception {
        String email = novoEmail();
        conta("/cadastro", cadastro(email, SENHA, "198.51.100.1")).andExpect(status().isAccepted());
        assertThat(jdbc.sql("SELECT count(*) FROM conta.usuario WHERE email = :e").param("e", email).query(Integer.class).single())
                .as("a conta só existe depois do código").isZero();

        String sessao = confirmarCadastro(email);
        conta("/sessao", Map.of("sessao", sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
        // No banco, só o hash do token e o hash da senha.
        assertThat(jdbc.sql("SELECT senha_hash FROM conta.usuario WHERE email = :e").param("e", email).query(String.class).single())
                .startsWith("$argon2id$");
    }

    @Test
    void cadastroDeEmailExistenteRespondeIgualEAvisaODono() throws Exception {
        String email = cadastrar();
        esperarIntervalo();
        int antes = CapturaEmails.ENVIADOS.size();
        conta("/cadastro", cadastro(email.toUpperCase(), SENHA, "198.51.100.2")).andExpect(status().isAccepted());
        assertThat(CapturaEmails.ENVIADOS).hasSize(antes + 1);
        assertThat(CapturaEmails.ultimoPara(email).orElseThrow().assunto()).contains("Tentativa de cadastro");
    }

    @Test
    void codigoErradoCincoVezesInvalidaOCadastro() throws Exception {
        String email = novoEmail();
        conta("/cadastro", cadastro(email, SENHA, "198.51.100.3")).andExpect(status().isAccepted());
        String certo = CapturaEmails.codigoPara(email);
        String errado = certo.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            conta("/cadastro/confirmar", Map.of("email", email, "codigo", errado)).andExpect(status().isBadRequest());
        }
        conta("/cadastro/confirmar", Map.of("email", email, "codigo", certo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Código inválido"));
    }

    @Test
    void senhaFracaOuEmailInvalidoDao400ComOCampo() throws Exception {
        conta("/cadastro", cadastro(novoEmail(), "curta", "198.51.100.4"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("senha"));
        conta("/cadastro", cadastro("sem-arroba", SENHA, "198.51.100.4"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("email"));
    }

    @Test
    void perfilDoCadastroVaiParaAContaEPodeSerTrocado() throws Exception {
        String email = novoEmail();
        conta("/cadastro", cadastro(email, SENHA, "198.51.100.20")).andExpect(status().isAccepted());
        String sessao = confirmarCadastro(email);
        conta("/sessao", Map.of("sessao", sessao))
                .andExpect(jsonPath("$.perfil.nome").value("Maria da Silva"))
                .andExpect(jsonPath("$.perfil.nascimento").value("1990-05-17"))
                .andExpect(jsonPath("$.perfil.uf").value("PE"))
                .andExpect(jsonPath("$.perfil.perfil").value("PESQUISADOR"));

        conta("/perfil", Map.of("sessao", sessao, "nome", "  Maria   da Silva Souza ", "nascimento", "1990-05-17", "uf", "SP", "perfil", "PROFESSOR"))
                .andExpect(status().isNoContent());
        conta("/sessao", Map.of("sessao", sessao))
                .andExpect(jsonPath("$.perfil.nome").value("Maria da Silva Souza"))
                .andExpect(jsonPath("$.perfil.uf").value("SP"))
                .andExpect(jsonPath("$.perfil.perfil").value("PROFESSOR"));
        conta("/perfil", Map.of("sessao", sessao, "nome", "Maria", "nascimento", "1990-05-17", "uf", "SP", "perfil", "PROFESSOR"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("nome"));
    }

    @Test
    void perfilInvalidoNoCadastroDa400ComOCampo() throws Exception {
        var corpo = new LinkedHashMap<String, Object>(cadastro(novoEmail(), SENHA, "198.51.100.21"));
        corpo.put("uf", "XX");
        conta("/cadastro", corpo).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("uf"));
        corpo.put("uf", "RJ");
        corpo.put("nascimento", "2020-01-01");
        conta("/cadastro", corpo).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("nascimento"));
        corpo.remove("perfil");
        corpo.put("nascimento", "2000-01-01");
        conta("/cadastro", corpo).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("perfil"));
        corpo.put("perfil", "OUTRO");
        corpo.put("aceite", false);
        conta("/cadastro", corpo).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("aceite"));
    }

    @Test
    void contaSemAceiteVigenteSoSalvaOPerfilComOAceite() throws Exception {
        String email = cadastrar();
        String sessao = entrar(email, SENHA, "198.51.100.22");
        conta("/sessao", Map.of("sessao", sessao)).andExpect(jsonPath("$.aceitePendente").value(false))
                .andExpect(jsonPath("$.aceiteVersao").value(br.dev.gfmachado.nexopublico.core.rule.PoliticaPrivacidade.VERSAO));
        jdbc.sql("UPDATE conta.usuario SET aceite_versao = NULL, aceite_em = NULL WHERE email = :e").param("e", email).update();
        conta("/sessao", Map.of("sessao", sessao)).andExpect(jsonPath("$.aceitePendente").value(true));
        var perfil = new LinkedHashMap<String, Object>(Map.of("sessao", sessao, "nome", "Maria da Silva", "nascimento", "1990-05-17",
                "uf", "PE", "perfil", "OUTRO"));
        conta("/perfil", perfil).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("aceite"));
        perfil.put("aceite", true);
        conta("/perfil", perfil).andExpect(status().isNoContent());
        conta("/sessao", Map.of("sessao", sessao)).andExpect(jsonPath("$.aceitePendente").value(false));
    }

    @Test
    void segundoCodigoEmMenosDeUmMinutoDa429() throws Exception {
        String email = novoEmail();
        conta("/cadastro", cadastro(email, SENHA, "198.51.100.5")).andExpect(status().isAccepted());
        conta("/cadastro", cadastro(email, SENHA, "198.51.100.5"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.limite").value("cota"));
    }

    @Test
    void entradaComSenhaSemCodigoEMensagemUnica() throws Exception {
        String email = cadastrar();
        conta("/entrada", Map.of("email", email, "senha", "senha errada qualquer", "ip", "198.51.100.6"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha incorretos."));
        conta("/entrada", Map.of("email", novoEmail(), "senha", SENHA, "ip", "198.51.100.6"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha incorretos."));
        String corpo = conta("/entrada", Map.of("email", email, "senha", SENHA, "ip", "198.51.100.6", "userAgent", "Mozilla/5.0 (X11; Linux) Firefox/140.0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.email").value(email))
                .andReturn().getResponse().getContentAsString();
        String sessao = JsonPath.read(corpo, "$.sessao");
        conta("/sessoes", Map.of("sessao", sessao))
                .andExpect(jsonPath("$[?(@.atual == true)].descricao").value(hasItem("Firefox em Linux")));
    }

    @Test
    void dezSenhasErradasNaContaBloqueiamPor15Minutos() throws Exception {
        String email = cadastrar();
        for (int i = 0; i < 10; i++) {
            conta("/entrada", Map.of("email", email, "senha", "errada " + i + " xxxxxx", "ip", "198.51.100." + (20 + i)))
                    .andExpect(status().isUnauthorized());
        }
        conta("/entrada", Map.of("email", email, "senha", SENHA, "ip", "198.51.100.40")).andExpect(status().isTooManyRequests());
    }

    @Test
    void recuperacaoTrocaASenhaEEncerraAsSessoes() throws Exception {
        String email = cadastrar();
        String sessao = entrar(email, SENHA, "198.51.100.41");
        esperarIntervalo();
        conta("/senha/recuperar", Map.of("email", email, "ip", "198.51.100.41")).andExpect(status().isAccepted());
        String codigo = CapturaEmails.codigoPara(email);
        String nova = "outra senha bem comprida";
        conta("/senha/recuperar/confirmar", Map.of("email", email, "codigo", codigo, "novaSenha", nova)).andExpect(status().isNoContent());

        conta("/sessao", Map.of("sessao", sessao)).andExpect(status().isUnauthorized());
        conta("/entrada", Map.of("email", email, "senha", SENHA, "ip", "198.51.100.42")).andExpect(status().isUnauthorized());
        entrar(email, nova, "198.51.100.42");
        // E-mail sem conta: mesma resposta, nenhum envio.
        int antes = CapturaEmails.ENVIADOS.size();
        conta("/senha/recuperar", Map.of("email", novoEmail(), "ip", "198.51.100.43")).andExpect(status().isAccepted());
        assertThat(CapturaEmails.ENVIADOS).hasSize(antes);
    }

    @Test
    void trocaDeEmailComCodigoNoNovoEAvisoNoAntigo() throws Exception {
        String email = cadastrar();
        String sessao = entrar(email, SENHA, "198.51.100.44");
        String novo = novoEmail();
        conta("/email/trocar", Map.of("sessao", sessao, "senha", "senha incorreta xx", "novoEmail", novo, "ip", "198.51.100.44"))
                .andExpect(status().isUnauthorized());
        conta("/email/trocar", Map.of("sessao", sessao, "senha", SENHA, "novoEmail", novo, "ip", "198.51.100.44"))
                .andExpect(status().isAccepted());
        conta("/email/trocar/confirmar", Map.of("sessao", sessao, "codigo", CapturaEmails.codigoPara(novo))).andExpect(status().isNoContent());

        conta("/sessao", Map.of("sessao", sessao)).andExpect(jsonPath("$.email").value(novo));
        assertThat(CapturaEmails.ultimoPara(email).orElseThrow().assunto()).contains("foi trocado");
    }

    @Test
    void exclusaoComCodigoApagaAContaEAsSessoes() throws Exception {
        String email = cadastrar();
        String sessao = entrar(email, SENHA, "198.51.100.45");
        conta("/exportar", Map.of("sessao", sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.email").value(email))
                .andExpect(jsonPath("$.sessoes.length()").value(2));
        esperarIntervalo();
        conta("/excluir", Map.of("sessao", sessao, "senha", SENHA, "ip", "198.51.100.45")).andExpect(status().isAccepted());
        conta("/excluir/confirmar", Map.of("sessao", sessao, "codigo", CapturaEmails.codigoPara(email))).andExpect(status().isNoContent());

        conta("/sessao", Map.of("sessao", sessao)).andExpect(status().isUnauthorized());
        assertThat(jdbc.sql("SELECT count(*) FROM conta.usuario WHERE lower(email) = lower(:e)").param("e", email)
                .query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM conta.sessao s WHERE NOT EXISTS (SELECT 1 FROM conta.usuario u WHERE u.id = s.usuario_id)")
                .query(Integer.class).single()).isZero();
    }

    @Test
    void sairDeTodasEncerraTodasAsSessoes() throws Exception {
        String email = cadastrar();
        String a = entrar(email, SENHA, "198.51.100.46");
        String b = entrar(email, SENHA, "198.51.100.46");
        conta("/sair", Map.of("sessao", a, "todas", true)).andExpect(status().isNoContent());
        conta("/sessao", Map.of("sessao", b)).andExpect(status().isUnauthorized());
    }

    @Test
    void exigeACredencialInterna() throws Exception {
        mvc.perform(post("/interno/conta/sessao").contentType(MediaType.APPLICATION_JSON).content("{\"sessao\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- auxiliares

    /** Intervalo mínimo entre dois códigos para o mesmo e-mail nos testes (1 s). */
    private static void esperarIntervalo() throws InterruptedException {
        Thread.sleep(1100);
    }

    /** Corpo de /cadastro com um perfil válido. */
    private static Map<String, Object> cadastro(String email, String senha, String ip) {
        return Map.of("email", email, "senha", senha, "ip", ip,
                "nome", "Maria da Silva", "nascimento", "1990-05-17", "uf", "pe", "perfil", "PESQUISADOR", "aceite", true);
    }

    private static String novoEmail() {
        return "teste-" + UUID.randomUUID().toString().substring(0, 8) + "@exemplo.com";
    }

    /** Cadastra e confirma; devolve o e-mail. */
    private String cadastrar() throws Exception {
        String email = novoEmail();
        conta("/cadastro", cadastro(email, SENHA, "203.0.113." + (Math.abs(email.hashCode()) % 250)))
                .andExpect(status().isAccepted());
        confirmarCadastro(email);
        return email;
    }

    private String confirmarCadastro(String email) throws Exception {
        String corpo = conta("/cadastro/confirmar", Map.of("email", email, "codigo", CapturaEmails.codigoPara(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(corpo, "$.sessao");
    }

    private String entrar(String email, String senha, String ip) throws Exception {
        String corpo = conta("/entrada", Map.of("email", email, "senha", senha, "ip", ip))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(corpo, "$.sessao");
    }

    private ResultActions conta(String caminho, Map<String, ?> corpo) throws Exception {
        return mvc.perform(post("/interno/conta" + caminho).with(httpBasic("frontend", "teste-interno"))
                .contentType(MediaType.APPLICATION_JSON).content(json(corpo)));
    }

    /** JSON de valores simples (texto sem aspas nem barras, booleanos). */
    private static String json(Map<String, ?> campos) {
        return new LinkedHashMap<>(campos).entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\":" + (e.getValue() instanceof Boolean b ? b.toString() : "\"" + e.getValue() + "\""))
                .collect(Collectors.joining(",", "{", "}"));
    }
}
