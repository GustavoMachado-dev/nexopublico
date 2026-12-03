package br.dev.gfmachado.nexopublico.application.usecases.cases.mail;

import java.util.List;

/**
 * HTML of the e-mails, with the site's visual identity: green, yellow and blue stripe at the top,
 * emblem and name ("Nexo" in green, "Público" in yellow), white card on a light-green background,
 * green buttons. Built for e-mail clients: table layout, inline styles, maximum width of 560 px,
 * no scripts, no tracking images and no external fonts. The only image is the emblem, served by
 * the site; without it, the name in text still identifies the sender.
 *
 * The colors are the site's (frontend: app/app.css).
 */
public final class EmailTemplate {

    /** Green of the buttons and of the first part of the stripe. */
    private static final String GREEN = "#1A8450";

    /** Dark green of "Nexo" in the name, of the code and of the section titles. */
    private static final String DARK_GREEN = "#0A4330";

    /** Light green of the background and of the code box. */
    private static final String LIGHT_GREEN = "#ECF7F0";

    /** Dashed border of the code box. */
    private static final String GREEN_BORDER = "#A7DCBC";

    /** Yellow of the middle part of the stripe. */
    private static final String YELLOW = "#F8C000";

    /** Yellow of "Público" in the name. */
    private static final String YELLOW_TEXT = "#B88600";

    /** Blue of the last part of the stripe and of the inline links. */
    private static final String BLUE = "#1860A0";

    /** Color of the card's text and of the item links. */
    private static final String TEXT = "#0F172A";

    /** Soft color of the footer and of the item dates. */
    private static final String SOFT = "#475569";

    /** Border of the card and line above the section titles. */
    private static final String BORDER = "#D9E2DC";

    /** Font of the text; IBM Plex Sans only where it is installed, since no external font is loaded. */
    private static final String SOURCE = "'IBM Plex Sans',-apple-system,'Segoe UI',Roboto,Helvetica,Arial,sans-serif";

    /** Monospaced font of the code and of the item dates. */
    private static final String MONO = "'IBM Plex Mono',SFMono-Regular,Menlo,Consolas,monospace";

    /** Static helpers only; the class is not instantiated. */
    private EmailTemplate() {}

    /** Complete HTML document of the message. siteUrl: site root, for the emblem and the name link. */
    public static String html(Message m, String siteUrl) {
        String site = siteUrl.replaceAll("/+$", "");
        StringBuilder body = new StringBuilder();

        for (Message.ParliamentaryBloc b : m.blocks()) {
            body.append(block(b));
        }

        StringBuilder footer = new StringBuilder();

        for (Message.ParliamentaryBloc b : m.footer()) {
            footer.append(footer(b));
        }

        return """
                <!doctype html>
                <html lang="pt-BR">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta name="color-scheme" content="light">
                <meta name="supported-color-schemes" content="light">
                <title>%1$s</title>
                </head>
                <body style="margin:0;padding:0;background:%2$s;">
                <div style="display:none;max-height:0;overflow:hidden;opacity:0;color:transparent;">%3$s</div>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" style="background:%2$s;">
                <tr><td align="center" style="padding:32px 16px;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" style="max-width:560px;">
                    <tr><td style="padding:0 4px 16px 4px;">
                      <a href="%4$s" style="text-decoration:none;">
                        <img src="%4$s/marca/emblema-email.png" width="32" height="32" alt="" style="vertical-align:middle;border:0;">
                        <span style="vertical-align:middle;font-family:%5$s;font-size:20px;font-weight:700;letter-spacing:-0.3px;color:%6$s;">Nexo<span style="color:%7$s;">Público</span></span>
                      </a>
                    </td></tr>
                    <tr><td style="background:#FFFFFF;border:1px solid %8$s;border-radius:12px;overflow:hidden;">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0">
                        <tr>
                          <td height="4" style="height:4px;line-height:4px;font-size:0;background:%9$s;width:60%%;">&nbsp;</td>
                          <td height="4" style="height:4px;line-height:4px;font-size:0;background:%10$s;width:25%%;">&nbsp;</td>
                          <td height="4" style="height:4px;line-height:4px;font-size:0;background:%11$s;width:15%%;">&nbsp;</td>
                        </tr>
                      </table>
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0">
                        <tr><td style="padding:28px 32px 32px 32px;font-family:%5$s;font-size:15px;line-height:1.6;color:%12$s;">
                %13$s
                        </td></tr>
                      </table>
                    </td></tr>
                    <tr><td style="padding:20px 8px 0 8px;font-family:%5$s;font-size:12px;line-height:1.6;color:%14$s;">
                %15$s
                    </td></tr>
                  </table>
                </td></tr>
                </table>
                </body>
                </html>
                """.formatted(
                    esc(m.subject()),
                    LIGHT_GREEN,
                    esc(preview(m.blocks())),
                    esc(site),
                    SOURCE,
                    DARK_GREEN,
                    YELLOW_TEXT,
                    BORDER,
                    GREEN,
                    YELLOW,
                    BLUE,
                    TEXT,
                    body,
                    SOFT,
                    footer
                );
    }

    /** HTML of one block of the body. */
    private static String block(Message.ParliamentaryBloc b) {
        return switch (b) {
            case Message.Paragraph p -> "<p style=\"margin:0 0 16px 0;\">" + esc(p.text()) + "</p>\n";
            case Message.Code c -> """
                    <table role="presentation" cellpadding="0" cellspacing="0" border="0" style="margin:8px 0 24px 0;">
                      <tr><td style="background:%s;border:1px dashed %s;border-radius:10px;padding:14px 24px;font-family:%s;font-size:30px;font-weight:600;letter-spacing:8px;color:%s;">%s</td></tr>
                    </table>
                    """.formatted(
                        LIGHT_GREEN,
                        GREEN_BORDER,
                        MONO,
                        DARK_GREEN,
                        esc(c.code())
                    );
            case Message.Button bt -> """
                    <table role="presentation" cellpadding="0" cellspacing="0" border="0" style="margin:8px 0 20px 0;">
                      <tr><td style="background:%s;border-radius:8px;">
                        <a href="%s" style="display:inline-block;padding:11px 20px;font-family:%s;font-size:14px;font-weight:600;color:#FFFFFF;text-decoration:none;">%s</a>
                      </td></tr>
                    </table>
                    """.formatted(
                        GREEN,
                        esc(bt.url()),
                        SOURCE,
                        esc(bt.label())
                    );
            case Message.Title t -> "<h2 style=\"margin:24px 0 8px 0;padding-top:16px;border-top:1px solid " + BORDER
                + ";font-size:16px;line-height:1.4;color:" + DARK_GREEN + ";\">" + esc(t.text()) + "</h2>\n";
            case Message.Item i -> """
                    <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" style="margin:0 0 10px 0;">
                      <tr>
                        <td valign="top" style="width:84px;padding:2px 12px 0 0;font-family:%s;font-size:12px;color:%s;white-space:nowrap;">%s</td>
                        <td valign="top" style="font-size:14px;line-height:1.5;"><a href="%s" style="color:%s;text-decoration:none;">%s</a></td>
                      </tr>
                    </table>
                    """.formatted(
                        MONO,
                        SOFT,
                        esc(i.date()),
                        esc(i.url()),
                        TEXT,
                        esc(i.text())
                    );
            case Message.Link l -> "<p style=\"margin:0 0 16px 0;\"><a href=\"" + esc(l.url()) + "\" style=\"color:" + BLUE
                + ";\">" + esc(l.label()) + "</a></p>\n";
        };
    }

    /** HTML of one block of the footer: a link keeps its address, any other block is plain text. */
    private static String footer(Message.ParliamentaryBloc b) {
        return switch (b) {
            case Message.Link l -> "<p style=\"margin:0 0 6px 0;\"><a href=\"" + esc(l.url()) + "\" style=\"color:" + SOFT
                + ";text-decoration:underline;\">" + esc(l.label()) + "</a></p>\n";
            default -> "<p style=\"margin:0 0 6px 0;\">" + esc(Message.textOf(b)) + "</p>\n";
        };
    }

    /** Preview text (shown next to the subject in the inbox): the first paragraph. */
    private static String preview(List<Message.ParliamentaryBloc> blocks) {
        return (
            blocks
            .stream()
            .filter(Message.Paragraph.class::isInstance)
            .map(b -> ((Message.Paragraph) b).text())
            .findFirst()
            .orElse("")
        );
    }

    /** Escapes the HTML special characters of a text; null becomes empty. */
    static String esc(String s) {
        if (s == null) {
            return "";
        }

        StringBuilder r = new StringBuilder(s.length() + 16);

        for (char c : s.toCharArray()) {
            switch (c) {
                case '&' -> r.append("&amp;");
                case '<' -> r.append("&lt;");
                case '>' -> r.append("&gt;");
                case '"' -> r.append("&quot;");
                case '\'' -> r.append("&#39;");
                default -> r.append(c);
            }
        }

        return r.toString();
    }
}
