package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.chaves.CriarChaveApiUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.chaves.ListarChavesApiUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.chaves.RevogarChaveApiUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.chaves.ValidarChaveApiUsecase;
import br.dev.gfmachado.nexopublico.core.model.ChaveApi;
import br.dev.gfmachado.nexopublico.core.port.conta.UsoChaveApiPorta;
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
public class ChavesApiService {

    private final CriarChaveApiUsecase criar;
    private final ListarChavesApiUsecase listar;
    private final RevogarChaveApiUsecase revogar;
    private final ValidarChaveApiUsecase validar;
    private final UsoChaveApiPorta uso;

    public ChavesApiService(CriarChaveApiUsecase criar, ListarChavesApiUsecase listar, RevogarChaveApiUsecase revogar,
                            ValidarChaveApiUsecase validar, UsoChaveApiPorta uso) {
        this.criar = criar;
        this.listar = listar;
        this.revogar = revogar;
        this.validar = validar;
        this.uso = uso;
    }

    public CriarChaveApiUsecase.Criada criar(CriarChaveApiUsecase.Pedido p) { return criar.executar(p); }

    @Transactional(readOnly = true, timeout = 10)
    public List<ChaveApi> listar(long usuarioId) { return listar.executar(usuarioId); }

    /** Uso diário das chaves da conta, de {@code desde} em diante (página de uso). */
    @Transactional(readOnly = true, timeout = 10)
    public List<UsoChaveApiPorta.DiaDeChave> uso(long usuarioId, LocalDate desde) { return uso.uso(usuarioId, desde); }

    /** Revoga e, depois do commit, esquece as validações em cache: a chave deixa de valer na hora. */
    public void revogar(RevogarChaveApiUsecase.Pedido p) {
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
