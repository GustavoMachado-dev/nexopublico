package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.source.FindSourceStatusUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.source.CheckSourceUsecase;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Disponibilidade da Câmara e situação das cargas, para o aviso do site. */
@Service
public class SourceService {

    private final CheckSourceUsecase verify;
    private final FindSourceStatusUsecase situation;

    public SourceService(CheckSourceUsecase verify, FindSourceStatusUsecase situation) {
        this.verify = verify;
        this.situation = situation;
    }

    /** Chamadas de rede fora de transação; cada registro é um comando próprio. */
    public List<SourceCheck> verify() {
        return verify.execute(null);
    }

    @Transactional(readOnly = true, timeout = 10)
    public ReferenceQueries.SourceStatus situation() {
        return situation.execute(null);
    }
}
