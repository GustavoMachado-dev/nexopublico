package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message;
import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.port.account.NewsPort;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** E-mail de alertas (texto simples e HTML, EmailTemplate): fatos com data e link, uma seção por item seguido, sem avaliação. */
final class AlertMessages {

    record Section(Follow followEntry, List<NewsPort.NewsItem> news) {}

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private AlertMessages() {}

    static String subject(int total, LocalDate hoje) {
        return "NexoPúblico: " + total + (total == 1 ? " novidade" : " novidades") + " no que você segue (" + DATE.format(hoje) + ")";
    }

    /** Uma seção por item seguido, com as novidades datadas e o link de cada uma; rodapé com gestão e descadastro. */
    static Message mensagem(int total, LocalDate hoje, List<Section> sections, String siteUrl, String unsubscription) {
        List<Message.ParliamentaryBloc> blocks = new ArrayList<>();
        blocks.add(new Message.Paragraph("Novidades nos itens que você segue no NexoPúblico."));
        for (Section s : sections) {
            blocks.add(new Message.Title(titulo(s.followEntry())));
            for (NewsPort.NewsItem n : s.news()) {
                blocks.add(new Message.Item(DATE.format(n.data()), n.texto(), siteUrl + n.caminho()));
            }
        }
        List<Message.ParliamentaryBloc> footer = List.of(
                new Message.Paragraph("Dados abertos da Câmara dos Deputados, atualizados uma vez por dia."),
                new Message.Link("Itens seguidos e frequência dos alertas", siteUrl + "/conta/seguindo"),
                new Message.Link("Para não receber mais estes e-mails", unsubscription));
        return new Message(subject(total, hoje), blocks, footer);
    }

    private static String titulo(Follow s) {
        String nome = s.nome() == null ? s.alvo() : s.nome();
        return switch (s.tipo()) {
            case DEPUTADO -> nome + " (deputado)";
            case PROPOSICAO -> nome + " (proposição)";
            case TEMA -> "Tema: " + nome;
            case PLENARIO -> nome;
        };
    }

}
