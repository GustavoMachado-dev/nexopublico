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

    private final ObjectProvider<JavaMailSender> sender;
    private final AccountsProperties props;

    public SmtpEmailSender(ObjectProvider<JavaMailSender> sender, AccountsProperties props) {
        this.sender = sender;
        this.props = props;
    }

    @Override
    public void send(Email email) {
        JavaMailSender smtp = sender.getIfAvailable();
        if (smtp == null) throw new IllegalStateException("SMTP não configurado (NEXO_SMTP_HOST)");
        MimeMessage mensagem = smtp.createMimeMessage();
        try {
            MimeMessageHelper m = new MimeMessageHelper(mensagem, email.html() != null, "UTF-8");
            m.setFrom(props.emailRemetente());
            m.setTo(email.to());
            m.setSubject(email.subject());
            if (email.html() != null) m.setText(email.texto(), email.html());
            else m.setText(email.texto());
            if (email.unsubscription() != null) {
                mensagem.setHeader("List-Unsubscribe", "<" + email.unsubscription() + ">");
                mensagem.setHeader("List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
            }
        } catch (MessagingException e) {
            throw new MailPreparationException(e);
        }
        smtp.send(mensagem);
    }
}
