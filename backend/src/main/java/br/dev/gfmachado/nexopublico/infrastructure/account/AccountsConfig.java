package br.dev.gfmachado.nexopublico.infrastructure.account;

import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;

/** Configuration of user accounts: validates the account settings at startup and exposes them to the application. */
@Configuration
@EnableConfigurationProperties(AccountsProperties.class)
public class AccountsConfig {

    /**
     * With accounts enabled, the application does not start without the codes secret: an empty secret would make the
     * HMAC useless.
     */
    @Bean
    AccountParameters accountParameters(AccountsProperties p) {
        String secret = p.codesSecret() == null ? "" : p.codesSecret();
        if (p.enabled() && secret.length() < 32) {
            throw new IllegalStateException("NEXO_SEGREDO_CODIGOS precisa de pelo menos 32 caracteres com as contas ligadas");
        }
        return new AccountParameters(secret.getBytes(StandardCharsets.UTF_8), p.codesInterval(), p.emailDailyCap(), p.codesFallbackEmail(),
                p.siteUrl().replaceAll("/$", ""), p.privacyEmail());
    }
}
