package br.dev.gfmachado.nexopublico.application.usecases.cases.mail;

import java.util.List;

/**
 * Content of an e-mail in blocks. The same content becomes plain text ({@link #text()}) and HTML
 * with the site's visual identity ({@link EmailTemplate#html}); both go together
 * (multipart/alternative), and the e-mail client shows whichever it can display.
 *
 * @param subject subject
 * @param blocks body, in order
 * @param footer footer, in smaller type
 */
public record Message(
    String subject,
    List<ParliamentaryBloc> blocks,
    List<ParliamentaryBloc> footer
) {

    /** Parts of the body and of the footer. */
    public sealed interface ParliamentaryBloc {}

    /** Paragraph. */
    public record Paragraph(
        String text
    ) implements ParliamentaryBloc {}

    /** Confirmation code, highlighted. */
    public record Code(
        String code
    ) implements ParliamentaryBloc {}

    /** Button (in plain text, the label followed by the address). */
    public record Button(
        String label,
        String url
    ) implements ParliamentaryBloc {}

    /** Section title. */
    public record Title(
        String text
    ) implements ParliamentaryBloc {}

    /** Dated item with a link (alert updates). */
    public record Item(
        String date,
        String text,
        String url
    ) implements ParliamentaryBloc {}

    /** Inline link: label and address. */
    public record Link(
        String label,
        String url
    ) implements ParliamentaryBloc {}

    /** Plain text: blocks separated by a blank line, footer after a dash. */
    public String text() {
        StringBuilder t = new StringBuilder();

        for (ParliamentaryBloc b : blocks) {
            if (!t.isEmpty()) {
                t.append(b instanceof Item ? "\n" : "\n\n");
            }

            t.append(textOf(b));
        }

        if (!footer.isEmpty()) {
            t.append("\n\n—");

            for (ParliamentaryBloc b : footer) {
                t.append("\n").append(textOf(b));
            }
        }

        return t.toString();
    }

    /** One block in plain text. */
    public static String textOf(ParliamentaryBloc b) {
        return switch (b) {
            case Paragraph p -> p.text();
            case Code c -> "    " + c.code();
            case Button bt -> bt.label() + ": " + bt.url();
            case Title ti -> ti.text();
            case Item i -> "  - " + i.date() + " · " + i.text() + "\n    " + i.url();
            case Link l -> l.label() + ": " + l.url();
        };
    }
}
