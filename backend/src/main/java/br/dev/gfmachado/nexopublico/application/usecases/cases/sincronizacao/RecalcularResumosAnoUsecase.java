package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ComportamentoVotos;
import br.dev.gfmachado.nexopublico.core.model.OrientacaoBancada;
import br.dev.gfmachado.nexopublico.core.model.VotoNominal;
import br.dev.gfmachado.nexopublico.core.port.ResumoAtividadePorta;
import br.dev.gfmachado.nexopublico.core.rule.CalculoComportamento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Recalcula os resumos de atividade de um ano (os de gastos são recalculados pela carga de despesas):
 *   1. lê os votos nominais e as orientações do Plenário
 *   2. calcula fidelidade, alinhamento e placar por partido em memória (CalculoComportamento)
 *   3. grava os resultados
 *   4. recalcula presença em votações e reuniões e produção legislativa (SQL)
 */
@Component
public class RecalcularResumosAnoUsecase implements Usecase<Integer, ResultadoCargaDTO> {

    private static final Logger log = LoggerFactory.getLogger(RecalcularResumosAnoUsecase.class);

    private final ResumoAtividadePorta resumos;

    public RecalcularResumosAnoUsecase(ResumoAtividadePorta resumos) {
        this.resumos = resumos;
    }

    @Override
    public ResultadoCargaDTO executar(Integer ano) {
        Instant inicio = Instant.now();
        List<VotoNominal> votos = resumos.votosNominais(ano);
        List<OrientacaoBancada> orientacoes = resumos.orientacoesPlenario(ano);

        ComportamentoVotos comportamento = CalculoComportamento.calcular(votos, orientacoes);
        resumos.gravarComportamento(ano, comportamento);
        resumos.recalcularPresencaEProducao(ano);

        int semBancada = comportamento.votosPlenario() - comportamento.votosComBancada();
        log.info("Resumos de {}: {} votos nominais; no Plenário, {} de {} com a bancada do partido identificada",
                ano, votos.size(), comportamento.votosComBancada(), comportamento.votosPlenario());
        return ResultadoCargaDTO.concluida(0, "resumos", ano, votos.size(), comportamento.deputados().size(),
                semBancada, Duration.between(inicio, Instant.now()));
    }
}
