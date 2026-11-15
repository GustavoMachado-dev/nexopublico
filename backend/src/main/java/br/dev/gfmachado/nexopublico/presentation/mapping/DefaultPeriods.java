package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.rule.DefaultPeriod;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Valores padrão de ano e período das consultas, a partir do dado mais recente da base (DefaultPeriod), para que
 * nenhuma página dependa de o visitante escolher um período com dados. As datas vêm da situação dos dados, em
 * cache e limpa ao fim de cada carga.
 */
@Component
public class DefaultPeriods {

    private final ReferencesService referencias;

    public DefaultPeriods(ReferencesService referencias) {
        this.referencias = referencias;
    }

    public int anoDespesas() {
        return DefaultPeriod.ano(datas().anoDespesas(), Dates.hoje());
    }

    public int anoTramitacoes() {
        return DefaultPeriod.ano(datas().anoTramitacoes(), Dates.hoje());
    }

    /** Ano das reuniões de um órgão: o do último evento da base. */
    public int anoEventos() {
        LocalDate ultimo = datas().ultimoEvento();
        return DefaultPeriod.ano(ultimo == null ? null : ultimo.getYear(), Dates.hoje());
    }

    public LocalDate fimVotacoes() {
        return DefaultPeriod.fim(datas().ultimaVotacao(), Dates.hoje());
    }

    public LocalDate inicioAgenda() {
        return DefaultPeriod.inicioAgenda(datas().ultimoEvento(), Dates.hoje());
    }

    private ReferenceQueries.DatabaseDates datas() {
        return referencias.situacaoDados().datas();
    }
}
