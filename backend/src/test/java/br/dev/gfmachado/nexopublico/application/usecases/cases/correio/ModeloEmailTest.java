package br.dev.gfmachado.nexopublico.application.usecases.cases.correio;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ModeloEmailTest {

    private final Mensagem m = new Mensagem("Seu código: 123456", List.of(
            new Mensagem.Paragrafo("Use este código <agora> & já:"),
            new Mensagem.Codigo("123456"),
            new Mensagem.Titulo("Fulano (deputado)"),
            new Mensagem.Item("01/10/2026", "Votou \"Sim\"", "https://site/votacoes/1?a=1&b=2"),
            new Mensagem.Botao("Entrar", "https://site/entrar")),
            List.of(new Mensagem.Paragrafo("Rodapé."), new Mensagem.Link("Descadastrar", "https://site/descadastro?u=1&t=x")));

    @Test
    void htmlTemIdentidadeConteudoEscapado() {
        String h = ModeloEmail.html(m, "https://site/");
        assertThat(h).startsWith("<!doctype html>")
                .contains("https://site/marca/emblema-email.png")
                .contains("Nexo<span")
                .contains("123456")
                .contains("Use este código &lt;agora&gt; &amp; já:")
                .contains("Votou &quot;Sim&quot;")
                .contains("href=\"https://site/votacoes/1?a=1&amp;b=2\"")
                .contains("href=\"https://site/entrar\"")
                .contains("href=\"https://site/descadastro?u=1&amp;t=x\"")
                .doesNotContain("<script")
                .doesNotContain("%%");
    }

    @Test
    void textoSimplesTemOMesmoConteudo() {
        assertThat(m.texto())
                .contains("Use este código <agora> & já:")
                .contains("    123456")
                .contains("  - 01/10/2026 · Votou \"Sim\"\n    https://site/votacoes/1?a=1&b=2")
                .contains("Entrar: https://site/entrar")
                .endsWith("—\nRodapé.\nDescadastrar: https://site/descadastro?u=1&t=x");
    }
}
