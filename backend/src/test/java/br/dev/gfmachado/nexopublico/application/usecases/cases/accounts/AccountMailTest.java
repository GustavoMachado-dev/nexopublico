package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message;
import br.dev.gfmachado.nexopublico.core.exception.ServiceBusyException;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.port.account.EmailLogPort;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Shares of the daily cap: cap 10, of which 3 are kept for the codes of existing accounts. */
class AccountMailTest {

    private final List<String> sent = new ArrayList<>();
    private final Log log = new Log();
    private final AccountMail mail = new AccountMail(
            email -> sent.add(email.to()),
            log,
            new AccountParameters(new byte[32], Duration.ofSeconds(60), 10, 3, "https://site", "privacidade@site"));
    private final Message m = new Message("Seu código", List.of(new Message.Code("123456")), List.of());

    @Test
    void registrationCodeStopsAtTheCapMinusTheReserve() {
        log.sentToday = 7;
        assertThatThrownBy(() -> mail.registrationCode("CODIGO_CADASTRO", "a@exemplo.com", m))
                .isInstanceOf(ServiceBusyException.class);
        assertThat(log.situations).containsExactly(EmailLogPort.Situation.CAP_REACHED);
        assertThat(sent).isEmpty();
    }

    @Test
    void accountCodeStillFitsInTheReserve() {
        log.sentToday = 7;
        mail.code("CODIGO_RECUPERACAO", 1L, "a@exemplo.com", m);
        log.sentToday = 9;
        mail.code("CODIGO_RECUPERACAO", 1L, "a@exemplo.com", m);
        assertThat(sent).hasSize(2);

        log.sentToday = 10;
        assertThatThrownBy(() -> mail.code("CODIGO_RECUPERACAO", 1L, "a@exemplo.com", m))
                .isInstanceOf(ServiceBusyException.class);
    }

    @Test
    void registrationCodeBelowItsShareIsSent() {
        log.sentToday = 6;
        mail.registrationCode("CODIGO_CADASTRO", "a@exemplo.com", m);
        assertThat(sent).containsExactly("a@exemplo.com");
        assertThat(log.situations).containsExactly(EmailLogPort.Situation.SENT);
    }

    /** Sending log with a fixed count for today. */
    private static final class Log implements EmailLogPort {

        int sentToday;
        final List<Situation> situations = new ArrayList<>();

        @Override
        public void register(Long userId, String kind, Situation situation) {
            situations.add(situation);
        }

        @Override
        public int sentSince(OffsetDateTime since) {
            return sentToday;
        }

        @Override
        public int deleteBefore(OffsetDateTime beforeTime) {
            return 0;
        }
    }
}
