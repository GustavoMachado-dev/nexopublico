package br.dev.gfmachado.nexopublico.application.usecases.cases.mail;

import java.util.List;

/**
 * Conteúdo de um e-mail em blocos. O mesmo conteúdo vira texto simples ({@link #texto()}) e HTML com a identidade
 * visual do site ({@link EmailTemplate#html}); os dois vão juntos (multipart/alternative), e o cliente de e-mail mostra
 * o que souber exibir.
 *
 * @param subject Assunto.
 * @param blocks  Corpo, na ordem.
 * @param footer  Rodapé, em letra menor.
 */
public record Message(String subject, List<ParliamentaryBloc> blocks, List<ParliamentaryBloc> footer) {

    /** Partes do corpo e do rodapé. */
    public sealed interface ParliamentaryBloc {}

    /** Pairágrafo. */
    public record Paragraph(String texto) implements ParliamentaryBloc {}

    /** Código de confirmação, em destaque. */
    public record Code(String codigo) implements ParliamentaryBloc {}

    /** Botão (no texto simples, o rótulo seguido do endereço). */
    public record Button(String label, String url) implements ParliamentaryBloc {}

    /** Título de seção. */
    public record Title(String texto) implements ParliamentaryBloc {}

    /** Item datado com link (novidades dos alertas). */
    public record Item(String data, String texto, String url) implements ParliamentaryBloc {}

    /** Link em linha: rótulo e endereço. */
    public record Link(String label, String url) implements ParliamentaryBloc {}

    /** Texto simples: blocos separados por linha em branco, rodapé depois de um travessão. */
    public String texto() {
        StringBuilder t = new StringBuilder();
        for (ParliamentaryBloc b : blocks) {
            if (!t.isEmpty()) t.append(b instanceof Item ? "\n" : "\n\n");
            t.append(textOf(b));
        }
        if (!footer.isEmpty()) {
            t.append("\n\n—");
            for (ParliamentaryBloc b : footer) t.append("\n").append(textOf(b));
        }
        return t.toString();
    }

    /** Um bloco em texto simples. */
    public static String textOf(ParliamentaryBloc b) {
        return switch (b) {
            case Paragraph p -> p.texto();
            case Code c -> "    " + c.codigo();
            case Button bt -> bt.label() + ": " + bt.url();
            case Title ti -> ti.texto();
            case Item i -> "  - " + i.data() + " · " + i.texto() + "\n    " + i.url();
            case Link l -> l.label() + ": " + l.url();
        };
    }
}
