package br.dev.gfmachado.nexopublico.application.usecases.cases.correio;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTemplateTest {

    private final Message m = new Message("Seu código: 123456", List.of(
            new Message.Paragraph("Use este código <agora> & já:"),
            new Message.Code("123456"),
            new Message.Title("Fulano (deputado)"),
            new Message.Item("01/10/2026", "Votou \"Sim\"", "https://site/votacoes/1?a=1&b=2"),
            new Message.Button("Entrar", "https://site/entrar")),
            List.of(new Message.Paragraph("Rodapé."), new Message.Link("Descadastrar", "https://site/descadastro?u=1&t=x")));

    @Test
    void htmlTemIdentidadeConteudoEscapado() {
        String h = EmailTemplate.html(m, "https://site/");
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
