package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys.CreateApiKeyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys.ListApiKeysUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys.RevokeApiKeyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys.ValidateApiKeyUsecase;
import br.dev.gfmachado.nexopublico.core.model.ApiKey;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyUsagePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Chaves de API pessoais (docs/spec-contas-ia-infra.md, C3). */
@Service
@Transactional(timeout = 10)
public class ApiKeysService {

    private final CreateApiKeyUsecase create;
    private final ListApiKeysUsecase list;
    private final RevokeApiKeyUsecase revoke;
    private final ValidateApiKeyUsecase validate;
    private final ApiKeyUsagePort usage;

    public ApiKeysService(CreateApiKeyUsecase create, ListApiKeysUsecase list, RevokeApiKeyUsecase revoke,
                            ValidateApiKeyUsecase validate, ApiKeyUsagePort usage) {
        this.create = create;
        this.list = list;
        this.revoke = revoke;
        this.validate = validate;
        this.usage = usage;
    }

    public CreateApiKeyUsecase.Created create(CreateApiKeyUsecase.Input p) { return create.execute(p); }

    @Transactional(readOnly = true, timeout = 10)
    public List<ApiKey> list(long userId) { return list.execute(userId); }

    /** Usage diário das chaves da conta, de {@code desde} em diante (página de uso). */
    @Transactional(readOnly = true, timeout = 10)
    public List<ApiKeyUsagePort.KeyDay> usage(long userId, LocalDate since) { return usage.usage(userId, since); }

    /** Revoga e, depois do commit, esquece as validações em cache: a chave deixa de valer na hora. */
    public void revoke(RevokeApiKeyUsecase.Input p) {
        revoke.execute(p);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                validate.forget();
            }
        });
    }

    /** Chamado a cada requisição com chave: sem transação, para só usar uma conexão quando o cache não tem a chave. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public Optional<Long> validate(String key) { return validate.execute(key); }
}
