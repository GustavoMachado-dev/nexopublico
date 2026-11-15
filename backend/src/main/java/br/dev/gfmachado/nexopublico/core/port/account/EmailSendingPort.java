package br.dev.gfmachado.nexopublico.core.port.account;

/** Envio de e-mail transacional (SMTP na implementação). Lança exceção se o envio falhar. */
public interface EmailSendingPort {

    /**
     * @param texto       Versão em texto simples (sempre enviada).
     * @param html        Versão em HTML, enviada junto com o texto (multipart/alternative); null: só texto.
     * @param unsubscription Endereço de descadastro de um clique (alertas): vira os cabeçalhos List-Unsubscribe e
     *                    List-Unsubscribe-Post (RFC 8058). Null nos e-mails da conta.
     */
    record Email(String to, String subject, String texto, String html, String unsubscription) {
        public Email(String to, String subject, String texto) {
            this(to, subject, texto, null, null);
        }
    }

    void send(Email email);
}
