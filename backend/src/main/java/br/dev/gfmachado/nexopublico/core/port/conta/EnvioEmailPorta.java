package br.dev.gfmachado.nexopublico.core.port.conta;

/** Envio de e-mail transacional (SMTP na implementação). Lança exceção se o envio falhar. */
public interface EnvioEmailPorta {

    record Email(String para, String assunto, String texto) {}

    void enviar(Email email);
}
