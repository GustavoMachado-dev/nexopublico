package br.dev.gfmachado.nexopublico.infrastructure.conta;

import br.dev.gfmachado.nexopublico.core.port.conta.EnvioEmailPorta;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * E-mail por SMTP (spring.mail.*, preenchidos por NEXO_SMTP_*). Sem servidor SMTP configurado, o envio falha com
 * exceção: o registro marca FALHOU, e quem pediu o código recebe a mensagem de serviço indisponível.
 */
@Component
public class EnvioEmailSmtp implements EnvioEmailPorta {

    private final ObjectProvider<JavaMailSender> remetente;
    private final ContasProperties propriedades;

    public EnvioEmailSmtp(ObjectProvider<JavaMailSender> remetente, ContasProperties propriedades) {
        this.remetente = remetente;
        this.propriedades = propriedades;
    }

    @Override
    public void enviar(Email email) {
        JavaMailSender smtp = remetente.getIfAvailable();
        if (smtp == null) throw new IllegalStateException("SMTP não configurado (NEXO_SMTP_HOST)");
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(propriedades.emailRemetente());
        mensagem.setTo(email.para());
        mensagem.setSubject(email.assunto());
        mensagem.setText(email.texto());
        smtp.send(mensagem);
    }
}
