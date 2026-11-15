package br.dev.gfmachado.nexopublico.core.port.account;

/** Envio de e-mail transacional (SMTP na implementação). Lança exceção se o envio falhar. */
public interface EmailSendingPort {

    /**
     * @param texto       Versão em texto simples (sempre enviada).
     * @param html        Versão em HTML, enviada junto com o texto (multipart/alternative); null: só texto.
     * @param descadastro Endereço de descadastro de um clique (alertas): vira os cabeçalhos List-Unsubscribe e
     *                    List-Unsubscribe-Post (RFC 8058). Null nos e-mails da conta.
     */
    record Email(String para, String assunto, String texto, String html, String descadastro) {
        public Email(String para, String assunto, String texto) {
            this(para, assunto, texto, null, null);
        }
    }

    void enviar(Email email);
}
