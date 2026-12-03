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

/** Personal API keys (docs/spec-contas-ia-infra.md, C3). */
@Service
@Transactional(timeout = 10)
public class ApiKeysService {

    private final CreateApiKeyUsecase create;
    private final ListApiKeysUsecase list;
    private final RevokeApiKeyUsecase revoke;
    private final ValidateApiKeyUsecase validate;
    private final ApiKeyUsagePort usage;

    /** Receives the API key use cases and the key usage store. */
    public ApiKeysService(
        CreateApiKeyUsecase create,
        ListApiKeysUsecase list,
        RevokeApiKeyUsecase revoke,
        ValidateApiKeyUsecase validate,
        ApiKeyUsagePort usage
    ) {
        this.create = create;
        this.list = list;
        this.revoke = revoke;
        this.validate = validate;
        this.usage = usage;
    }

    /** Creates a key; the key itself is returned only here. */
    public CreateApiKeyUsecase.Created create(CreateApiKeyUsecase.Input p) {
        return create.execute(p);
    }

    /** Keys of the account, read-only. */
    @Transactional(readOnly = true, timeout = 10)
    public List<ApiKey> list(long userId) {
        return list.execute(userId);
    }

    /** Daily usage of the account's keys, from {@code since} onwards (usage page). */
    @Transactional(readOnly = true, timeout = 10)
    public List<ApiKeyUsagePort.KeyDay> usage(long userId, LocalDate since) {
        return usage.usage(userId, since);
    }

    /** Revokes and, after the commit, forgets the cached validations: the key stops working immediately. */
    public void revoke(RevokeApiKeyUsecase.Input p) {
        revoke.execute(p);

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {

            /** Forgets the cached validations once the revocation is committed. */
            @Override
            public void afterCommit() {
                validate.forget();
            }
        });
    }

    /** Called on every keyed request: no transaction, so a connection is only used when the key is not cached. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public Optional<Long> validate(String key) {
        return validate.execute(key);
    }
}
