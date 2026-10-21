package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.service.ReferenciasService;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import br.dev.gfmachado.nexopublico.core.rule.PeriodoPadrao;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Valores padrão de ano e período das consultas, a partir do dado mais recente da base (PeriodoPadrao), para que
 * nenhuma página dependa de o visitante escolher um período com dados. As datas vêm da situação dos dados, em
 * cache e limpa ao fim de cada carga.
 */
@Component
public class PeriodosPadrao {

    private final ReferenciasService referencias;

    public PeriodosPadrao(ReferenciasService referencias) {
        this.referencias = referencias;
    }

    public int anoDespesas() {
        return PeriodoPadrao.ano(datas().anoDespesas(), Datas.hoje());
    }

    public int anoTramitacoes() {
        return PeriodoPadrao.ano(datas().anoTramitacoes(), Datas.hoje());
    }

    /** Ano das reuniões de um órgão: o do último evento da base. */
    public int anoEventos() {
        LocalDate ultimo = datas().ultimoEvento();
        return PeriodoPadrao.ano(ultimo == null ? null : ultimo.getYear(), Datas.hoje());
    }

    public LocalDate fimVotacoes() {
        return PeriodoPadrao.fim(datas().ultimaVotacao(), Datas.hoje());
    }

    public LocalDate inicioAgenda() {
        return PeriodoPadrao.inicioAgenda(datas().ultimoEvento(), Datas.hoje());
    }

    private ReferenciasConsulta.DatasDaBase datas() {
        return referencias.situacaoDados().datas();
    }
}
