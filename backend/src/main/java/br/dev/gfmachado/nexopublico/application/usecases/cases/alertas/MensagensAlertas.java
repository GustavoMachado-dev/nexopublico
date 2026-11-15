package br.dev.gfmachado.nexopublico.application.usecases.cases.alertas;

import br.dev.gfmachado.nexopublico.application.usecases.cases.correio.Mensagem;
import br.dev.gfmachado.nexopublico.core.model.Seguimento;
import br.dev.gfmachado.nexopublico.core.port.conta.NovidadesPorta;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** E-mail de alertas (texto simples e HTML, ModeloEmail): fatos com data e link, uma seção por item seguido, sem avaliação. */
final class MensagensAlertas {

    record Secao(Seguimento seguimento, List<NovidadesPorta.Novidade> novidades) {}

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private MensagensAlertas() {}

    static String assunto(int total, LocalDate hoje) {
        return "NexoPúblico: " + total + (total == 1 ? " novidade" : " novidades") + " no que você segue (" + DATA.format(hoje) + ")";
    }

    /** Uma seção por item seguido, com as novidades datadas e o link de cada uma; rodapé com gestão e descadastro. */
    static Mensagem mensagem(int total, LocalDate hoje, List<Secao> secoes, String siteUrl, String descadastro) {
        List<Mensagem.Bloco> blocos = new ArrayList<>();
        blocos.add(new Mensagem.Paragrafo("Novidades nos itens que você segue no NexoPúblico."));
        for (Secao s : secoes) {
            blocos.add(new Mensagem.Titulo(titulo(s.seguimento())));
            for (NovidadesPorta.Novidade n : s.novidades()) {
                blocos.add(new Mensagem.Item(DATA.format(n.data()), n.texto(), siteUrl + n.caminho()));
            }
        }
        List<Mensagem.Bloco> rodape = List.of(
                new Mensagem.Paragrafo("Dados abertos da Câmara dos Deputados, atualizados uma vez por dia."),
                new Mensagem.Link("Itens seguidos e frequência dos alertas", siteUrl + "/conta/seguindo"),
                new Mensagem.Link("Para não receber mais estes e-mails", descadastro));
        return new Mensagem(assunto(total, hoje), blocos, rodape);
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
