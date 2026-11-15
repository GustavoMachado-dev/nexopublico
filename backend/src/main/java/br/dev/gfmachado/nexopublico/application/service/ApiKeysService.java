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

    private final CreateApiKeyUsecase criar;
    private final ListApiKeysUsecase listar;
    private final RevokeApiKeyUsecase revogar;
    private final ValidateApiKeyUsecase validar;
    private final ApiKeyUsagePort uso;

    public ApiKeysService(CreateApiKeyUsecase criar, ListApiKeysUsecase listar, RevokeApiKeyUsecase revogar,
                            ValidateApiKeyUsecase validar, ApiKeyUsagePort uso) {
        this.criar = criar;
        this.listar = listar;
        this.revogar = revogar;
        this.validar = validar;
        this.uso = uso;
    }

    public CreateApiKeyUsecase.Created criar(CreateApiKeyUsecase.Input p) { return criar.executar(p); }

    @Transactional(readOnly = true, timeout = 10)
    public List<ApiKey> listar(long usuarioId) { return listar.executar(usuarioId); }

    /** Usage diário das chaves da conta, de {@code desde} em diante (página de uso). */
    @Transactional(readOnly = true, timeout = 10)
    public List<ApiKeyUsagePort.KeyDay> uso(long usuarioId, LocalDate desde) { return uso.uso(usuarioId, desde); }

    /** Revoga e, depois do commit, esquece as validações em cache: a chave deixa de valer na hora. */
    public void revogar(RevokeApiKeyUsecase.Input p) {
        revogar.executar(p);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                validar.esquecer();
            }
        });
    }

    /** Chamado a cada requisição com chave: sem transação, para só usar uma conexão quando o cache não tem a chave. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public Optional<Long> validar(String chave) { return validar.executar(chave); }
}
