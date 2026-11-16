package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message;
import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.port.account.NewsPort;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Alert e-mail (plain text and HTML, EmailTemplate): dated facts with a link, one section per followed item, with no
 * assessment.
 */
final class AlertMessages {

    record Section(Follow followEntry, List<NewsPort.NewsItem> news) {}

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private AlertMessages() {}

    static String subject(int total, LocalDate today) {
        return "NexoPúblico: " + total + (total == 1 ? " novidade" : " novidades") + " no que você segue (" + DATE.format(today) + ")";
    }

    /** One section per followed item, with dated updates and a link to each; footer with settings and unsubscribe. */
    static Message message(int total, LocalDate today, List<Section> sections, String siteUrl, String unsubscription) {
        List<Message.ParliamentaryBloc> blocks = new ArrayList<>();
        blocks.add(new Message.Paragraph("Novidades nos itens que você segue no NexoPúblico."));
        for (Section s : sections) {
            blocks.add(new Message.Title(title(s.followEntry())));
            for (NewsPort.NewsItem n : s.news()) {
                blocks.add(new Message.Item(DATE.format(n.date()), n.text(), siteUrl + n.path()));
            }
        }
        List<Message.ParliamentaryBloc> footer = List.of(
                new Message.Paragraph("Dados abertos da Câmara dos Deputados, atualizados uma vez por dia."),
                new Message.Link("Itens seguidos e frequência dos alertas", siteUrl + "/conta/seguindo"),
                new Message.Link("Para não receber mais estes e-mails", unsubscription));
        return new Message(subject(total, today), blocks, footer);
    }

    private static String title(Follow s) {
        String name = s.name() == null ? s.target() : s.name();
        return switch (s.kind()) {
            case DEPUTADO -> name + " (deputado)";
            case PROPOSICAO -> name + " (proposição)";
            case TEMA -> "Tema: " + name;
            case PLENARIO -> name;
        };
    }

}
