package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.fonte.FindSourceStatusUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.fonte.CheckSourceUsecase;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenceQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Disponibilidade da Câmara e situação das cargas, para o aviso do site. */
@Service
public class SourceService {

    private final CheckSourceUsecase verificar;
    private final FindSourceStatusUsecase situacao;

    public SourceService(CheckSourceUsecase verificar, FindSourceStatusUsecase situacao) {
        this.verificar = verificar;
        this.situacao = situacao;
    }

    /** Chamadas de rede fora de transação; cada registro é um comando próprio. */
    public List<SourceCheck> verificar() {
        return verificar.executar(null);
    }

    @Transactional(readOnly = true, timeout = 10)
    public ReferenceQueries.SourceStatus situacao() {
        return situacao.executar(null);
    }
}
