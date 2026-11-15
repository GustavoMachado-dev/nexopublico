package br.dev.gfmachado.nexopublico.application.usecases.cases.alertas;

import br.dev.gfmachado.nexopublico.application.usecases.cases.correio.Message;
import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.port.conta.NewsPort;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** E-mail de alertas (texto simples e HTML, EmailTemplate): fatos com data e link, uma seção por item seguido, sem avaliação. */
final class AlertMessages {

    record Section(Follow seguimento, List<NewsPort.NewsItem> novidades) {}

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private AlertMessages() {}

    static String assunto(int total, LocalDate hoje) {
        return "NexoPúblico: " + total + (total == 1 ? " novidade" : " novidades") + " no que você segue (" + DATA.format(hoje) + ")";
    }

    /** Uma seção por item seguido, com as novidades datadas e o link de cada uma; rodapé com gestão e descadastro. */
    static Message mensagem(int total, LocalDate hoje, List<Section> secoes, String siteUrl, String descadastro) {
        List<Message.ParliamentaryBloc> blocos = new ArrayList<>();
        blocos.add(new Message.Paragraph("Novidades nos itens que você segue no NexoPúblico."));
        for (Section s : secoes) {
            blocos.add(new Message.Title(titulo(s.seguimento())));
            for (NewsPort.NewsItem n : s.novidades()) {
                blocos.add(new Message.Item(DATA.format(n.data()), n.texto(), siteUrl + n.caminho()));
            }
        }
        List<Message.ParliamentaryBloc> rodape = List.of(
                new Message.Paragraph("Dados abertos da Câmara dos Deputados, atualizados uma vez por dia."),
                new Message.Link("Itens seguidos e frequência dos alertas", siteUrl + "/conta/seguindo"),
                new Message.Link("Para não receber mais estes e-mails", descadastro));
        return new Message(assunto(total, hoje), blocos, rodape);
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
