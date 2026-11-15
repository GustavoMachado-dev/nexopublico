package br.dev.gfmachado.nexopublico.application.usecases.cases.correio;

import java.util.List;

/**
 * HTML dos e-mails, com a identidade visual do site: faixa verde, amarela e azul no topo, emblema e nome ("Nexo" em
 * verde, "Público" em amarelo), cartão branco sobre fundo verde-claro, botões verdes. Feito para clientes de e-mail:
 * layout em tabelas, estilos em linha, largura máxima de 560 px, sem scripts, sem imagens de rastreamento e sem fontes
 * externas. A única imagem é o emblema, servido pelo site; sem ela, o nome em texto continua identificando o remetente.
 */
public final class EmailTemplate {

    // Cores do site (frontend: app/app.css).
    private static final String VERDE = "#1A8450";
    private static final String VERDE_ESCURO = "#0A4330";
    private static final String VERDE_CLARO = "#ECF7F0";
    private static final String VERDE_BORDA = "#A7DCBC";
    private static final String AMARELO = "#F8C000";
    private static final String AMARELO_TEXTO = "#B88600";
    private static final String AZUL = "#1860A0";
    private static final String TEXTO = "#0F172A";
    private static final String SUAVE = "#475569";
    private static final String BORDA = "#D9E2DC";
    private static final String FONTE = "'IBM Plex Sans',-apple-system,'Segoe UI',Roboto,Helvetica,Arial,sans-serif";
    private static final String MONO = "'IBM Plex Mono',SFMono-Regular,Menlo,Consolas,monospace";

    private EmailTemplate() {}

    /** Documento HTML completo da mensagem. siteUrl: raiz do site, para o emblema e o link do nome. */
    public static String html(Message m, String siteUrl) {
        String site = siteUrl.replaceAll("/+$", "");
        StringBuilder corpo = new StringBuilder();
        for (Message.ParliamentaryBloc b : m.blocos()) corpo.append(bloco(b));
        StringBuilder rodape = new StringBuilder();
        for (Message.ParliamentaryBloc b : m.rodape()) rodape.append(rodape(b));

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
                """.formatted(esc(m.assunto()), VERDE_CLARO, esc(previa(m.blocos())), esc(site), FONTE, VERDE_ESCURO, AMARELO_TEXTO,
                BORDA, VERDE, AMARELO, AZUL, TEXTO, corpo, SUAVE, rodape);
    }

    private static String bloco(Message.ParliamentaryBloc b) {
        return switch (b) {
            case Message.Paragraph p -> "<p style=\"margin:0 0 16px 0;\">" + esc(p.texto()) + "</p>\n";
            case Message.Code c -> """
                    <table role="presentation" cellpadding="0" cellspacing="0" border="0" style="margin:8px 0 24px 0;">
                      <tr><td style="background:%s;border:1px dashed %s;border-radius:10px;padding:14px 24px;font-family:%s;font-size:30px;font-weight:600;letter-spacing:8px;color:%s;">%s</td></tr>
                    </table>
                    """.formatted(VERDE_CLARO, VERDE_BORDA, MONO, VERDE_ESCURO, esc(c.codigo()));
            case Message.Button bt -> """
                    <table role="presentation" cellpadding="0" cellspacing="0" border="0" style="margin:8px 0 20px 0;">
                      <tr><td style="background:%s;border-radius:8px;">
                        <a href="%s" style="display:inline-block;padding:11px 20px;font-family:%s;font-size:14px;font-weight:600;color:#FFFFFF;text-decoration:none;">%s</a>
                      </td></tr>
                    </table>
                    """.formatted(VERDE, esc(bt.url()), FONTE, esc(bt.rotulo()));
            case Message.Title t -> "<h2 style=\"margin:24px 0 8px 0;padding-top:16px;border-top:1px solid " + BORDA
                    + ";font-size:16px;line-height:1.4;color:" + VERDE_ESCURO + ";\">" + esc(t.texto()) + "</h2>\n";
            case Message.Item i -> """
                    <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0" style="margin:0 0 10px 0;">
                      <tr>
                        <td valign="top" style="width:84px;padding:2px 12px 0 0;font-family:%s;font-size:12px;color:%s;white-space:nowrap;">%s</td>
                        <td valign="top" style="font-size:14px;line-height:1.5;"><a href="%s" style="color:%s;text-decoration:none;">%s</a></td>
                      </tr>
                    </table>
                    """.formatted(MONO, SUAVE, esc(i.data()), esc(i.url()), TEXTO, esc(i.texto()));
            case Message.Link l -> "<p style=\"margin:0 0 16px 0;\"><a href=\"" + esc(l.url()) + "\" style=\"color:" + AZUL
                    + ";\">" + esc(l.rotulo()) + "</a></p>\n";
        };
    }

    private static String rodape(Message.ParliamentaryBloc b) {
        return switch (b) {
            case Message.Link l -> "<p style=\"margin:0 0 6px 0;\"><a href=\"" + esc(l.url()) + "\" style=\"color:" + SUAVE
                    + ";text-decoration:underline;\">" + esc(l.rotulo()) + "</a></p>\n";
            default -> "<p style=\"margin:0 0 6px 0;\">" + esc(Message.textoDe(b)) + "</p>\n";
        };
    }

    /** Texto da prévia (mostrado ao lado do assunto na caixa de entrada): o primeiro parágrafo. */
    private static String previa(List<Message.ParliamentaryBloc> blocos) {
        return blocos.stream().filter(Message.Paragraph.class::isInstance).map(b -> ((Message.Paragraph) b).texto())
                .findFirst().orElse("");
    }

    static String esc(String s) {
        if (s == null) return "";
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
