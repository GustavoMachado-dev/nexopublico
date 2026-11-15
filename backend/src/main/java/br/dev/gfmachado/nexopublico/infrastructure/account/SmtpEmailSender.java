package br.dev.gfmachado.nexopublico.infrastructure.account;

import br.dev.gfmachado.nexopublico.core.port.account.EmailSendingPort;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/**
 * E-mail por SMTP (spring.mail.*, preenchidos por NEXO_SMTP_*). Sem servidor SMTP configurado, o envio falha com
 * exceção: o registro marca FALHOU, e quem pediu o código recebe a mensagem de serviço indisponível.
 */
@Component
public class SmtpEmailSender implements EmailSendingPort {

    private final ObjectProvider<JavaMailSender> remetente;
    private final AccountsProperties propriedades;

    public SmtpEmailSender(ObjectProvider<JavaMailSender> remetente, AccountsProperties propriedades) {
        this.remetente = remetente;
        this.propriedades = propriedades;
    }

    @Override
    public void enviar(Email email) {
        JavaMailSender smtp = remetente.getIfAvailable();
        if (smtp == null) throw new IllegalStateException("SMTP não configurado (NEXO_SMTP_HOST)");
        MimeMessage mensagem = smtp.createMimeMessage();
        try {
            MimeMessageHelper m = new MimeMessageHelper(mensagem, email.html() != null, "UTF-8");
            m.setFrom(propriedades.emailRemetente());
            m.setTo(email.para());
            m.setSubject(email.assunto());
            if (email.html() != null) m.setText(email.texto(), email.html());
            else m.setText(email.texto());
            if (email.descadastro() != null) {
                mensagem.setHeader("List-Unsubscribe", "<" + email.descadastro() + ">");
                mensagem.setHeader("List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
            }
        } catch (MessagingException e) {
            throw new MailPreparationException(e);
        }
        smtp.send(mensagem);
    }
}
