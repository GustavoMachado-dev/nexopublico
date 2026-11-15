package br.dev.gfmachado.nexopublico;

import br.dev.gfmachado.nexopublico.core.port.account.EmailSendingPort;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Envio de e-mail dos testes: guarda as mensagens em memória, no lugar do SMTP. */
@TestConfiguration(proxyBeanMethods = false)
public class EmailCapture {

    public static final List<EmailSendingPort.Email> ENVIADOS = new CopyOnWriteArrayList<>();
    private static final Pattern CODE = Pattern.compile("\\b(\\d{6})\\b");

    @Bean
    @Primary
    EmailSendingPort capturesEmails() {
        return ENVIADOS::add;
    }

    /** Último e-mail enviado ao endereço. */
    public static Optional<EmailSendingPort.Email> lastFor(String to) {
        for (int i = ENVIADOS.size() - 1; i >= 0; i--) if (ENVIADOS.get(i).to().equalsIgnoreCase(to)) return Optional.of(ENVIADOS.get(i));
        return Optional.empty();
    }

    /** Código de 6 dígitos do último e-mail enviado ao endereço. */
    public static String codeFor(String to) {
        EmailSendingPort.Email e = lastFor(to).orElseThrow(() -> new AssertionError("nenhum e-mail para " + to));
        Matcher m = CODE.matcher(e.texto());
        if (!m.find()) throw new AssertionError("e-mail sem código: " + e.subject());
        return m.group(1);
    }
}
