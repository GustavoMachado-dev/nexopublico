package br.dev.gfmachado.nexopublico.infrastructure.account;

import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;

@Configuration
@EnableConfigurationProperties(AccountsProperties.class)
public class AccountsConfig {

    /** Com as contas ligadas, sem segredo dos códigos a aplicação não sobe: um segredo vazio tornaria o HMAC inútil. */
    @Bean
    AccountParameters parametrosConta(AccountsProperties p) {
        String segredo = p.segredoCodigos() == null ? "" : p.segredoCodigos();
        if (p.habilitado() && segredo.length() < 32) {
            throw new IllegalStateException("NEXO_SEGREDO_CODIGOS precisa de pelo menos 32 caracteres com as contas ligadas");
        }
        return new AccountParameters(segredo.getBytes(StandardCharsets.UTF_8), p.intervaloCodigos(), p.emailTetoDiario(), p.emailReservaCodigos(),
                p.siteUrl().replaceAll("/$", ""), p.emailPrivacidade());
    }
}
