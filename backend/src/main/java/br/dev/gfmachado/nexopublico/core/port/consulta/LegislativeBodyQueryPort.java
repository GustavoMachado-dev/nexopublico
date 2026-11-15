package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.LegislativeBodyQueries;

import java.util.Optional;

public interface LegislativeBodyQueryPort {

    Page<LegislativeBodyQueries.Listing> listar(LegislativeBodyQueries.Filter filtro);

    /** Órgão com cadastro, composição e pendências atuais; reuniões e presença são restritas ao ano {@code ano}. */
    Optional<LegislativeBodyQueries.Detail> detalhe(int id, int ano);

    Page<LegislativeBodyQueries.LegislativeEvent> eventos(LegislativeBodyQueries.LegislativeEventFilter filtro);
}
