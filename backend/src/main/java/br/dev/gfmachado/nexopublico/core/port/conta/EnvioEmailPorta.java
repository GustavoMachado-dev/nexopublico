package br.dev.gfmachado.nexopublico.core.port.conta;

/** Envio de e-mail transacional (SMTP na implementação). Lança exceção se o envio falhar. */
public interface EnvioEmailPorta {

    /**
     * @param descadastro Endereço de descadastro de um clique (alertas): vira os cabeçalhos List-Unsubscribe e
     *                    List-Unsubscribe-Post (RFC 8058). Null nos e-mails da conta.
     */
    record Email(String para, String assunto, String texto, String descadastro) {
        public Email(String para, String assunto, String texto) {
            this(para, assunto, texto, null);
        }
    }

    void enviar(Email email);
}
