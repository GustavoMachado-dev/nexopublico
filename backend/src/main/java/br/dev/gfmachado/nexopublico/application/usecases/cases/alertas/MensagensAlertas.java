package br.dev.gfmachado.nexopublico.application.usecases.cases.alertas;

import br.dev.gfmachado.nexopublico.core.model.Seguimento;
import br.dev.gfmachado.nexopublico.core.port.conta.NovidadesPorta;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Texto do e-mail de alertas: fatos com data e link, uma seção por item seguido, sem avaliação. */
final class MensagensAlertas {

    record Secao(Seguimento seguimento, List<NovidadesPorta.Novidade> novidades) {}

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private MensagensAlertas() {}

    static String assunto(int total, LocalDate hoje) {
        return "NexoPúblico: " + total + (total == 1 ? " novidade" : " novidades") + " no que você segue (" + DATA.format(hoje) + ")";
    }

    static String texto(List<Secao> secoes, String siteUrl, String descadastro) {
        StringBuilder t = new StringBuilder("Novidades nos itens que você segue no NexoPúblico.\n");
        for (Secao s : secoes) {
            t.append("\n").append(titulo(s.seguimento())).append("\n");
            for (NovidadesPorta.Novidade n : s.novidades()) {
                t.append("  - ").append(DATA.format(n.data())).append(" · ").append(n.texto()).append("\n")
                        .append("    ").append(siteUrl).append(n.caminho()).append("\n");
            }
        }
        t.append("""

                —
                Dados abertos da Câmara dos Deputados, atualizados uma vez por dia.
                Itens seguidos e frequência dos alertas: %s/conta/seguindo
                Para não receber mais estes e-mails: %s
                """.formatted(siteUrl, descadastro));
        return t.toString();
    }

    private static String titulo(Seguimento s) {
        String nome = s.nome() == null ? s.alvo() : s.nome();
        return switch (s.tipo()) {
            case DEPUTADO -> nome + " (deputado)";
            case PROPOSICAO -> nome + " (proposição)";
            case TEMA -> "Tema: " + nome;
            case PLENARIO -> nome;
        };
    }

}
