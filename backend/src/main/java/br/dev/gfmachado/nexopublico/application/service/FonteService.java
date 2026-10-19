package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.fonte.BuscarSituacaoFonteUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.fonte.VerificarFonteUsecase;
import br.dev.gfmachado.nexopublico.core.model.VerificacaoFonte;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Disponibilidade da Câmara e situação das cargas, para o aviso do site. */
@Service
public class FonteService {

    private final VerificarFonteUsecase verificar;
    private final BuscarSituacaoFonteUsecase situacao;

    public FonteService(VerificarFonteUsecase verificar, BuscarSituacaoFonteUsecase situacao) {
        this.verificar = verificar;
        this.situacao = situacao;
    }

    /** Chamadas de rede fora de transação; cada registro é um comando próprio. */
    public List<VerificacaoFonte> verificar() {
        return verificar.executar(null);
    }

    @Transactional(readOnly = true, timeout = 10)
    public ReferenciasConsulta.SituacaoFonte situacao() {
        return situacao.executar(null);
    }
}
