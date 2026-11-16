package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.service.AccountsService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.CleanUpAccountsUsecase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Account data retention, once a day at 04:30 (Brasília time). Only when accounts are enabled. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "nexopublico.contas.habilitado", havingValue = "true")
public class AccountCleanup {

    private static final Logger log = LoggerFactory.getLogger(AccountCleanup.class);

    private final AccountsService accounts;

    public AccountCleanup(AccountsService accounts) {
        this.accounts = accounts;
    }

    @Scheduled(cron = "0 30 4 * * *", zone = "America/Sao_Paulo")
    public void clear() {
        CleanUpAccountsUsecase.Summary r = accounts.clear();
        log.info("Account cleanup: {}", r);
    }
}
