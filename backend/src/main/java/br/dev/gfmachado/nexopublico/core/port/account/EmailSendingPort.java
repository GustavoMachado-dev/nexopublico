package br.dev.gfmachado.nexopublico.core.port.account;

/** Transactional email sending (SMTP in the implementation). Throws if sending fails. */
public interface EmailSendingPort {

    /**
     * @param text       Plain-text version (always sent).
     * @param html        HTML version, sent along with the text (multipart/alternative); null: text only.
     * @param unsubscription One-click unsubscribe address (alerts): becomes the List-Unsubscribe and
     *                    List-Unsubscribe-Post headers (RFC 8058). Null in account emails.
     */
    record Email(String to, String subject, String text, String html, String unsubscription) {
        public Email(String to, String subject, String text) {
            this(to, subject, text, null, null);
        }
    }

    void send(Email email);
}
