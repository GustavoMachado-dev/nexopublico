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
 * E-mail over SMTP (spring.mail.*, filled from NEXO_SMTP_*). Without a configured SMTP server, sending fails with
 * an exception: the record is marked {@code FALHOU}, and whoever requested the code gets the service-unavailable
 * message.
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
        MimeMessage message = smtp.createMimeMessage();
        try {
            MimeMessageHelper m = new MimeMessageHelper(message, email.html() != null, "UTF-8");
            m.setFrom(props.senderEmail());
            m.setTo(email.to());
            m.setSubject(email.subject());
            if (email.html() != null) m.setText(email.text(), email.html());
            else m.setText(email.text());
            if (email.unsubscription() != null) {
                message.setHeader("List-Unsubscribe", "<" + email.unsubscription() + ">");
                message.setHeader("List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
            }
        } catch (MessagingException e) {
            throw new MailPreparationException(e);
        }
        smtp.send(message);
    }
}
