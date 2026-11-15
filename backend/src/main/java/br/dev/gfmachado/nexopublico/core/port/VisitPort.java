package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.model.Visits;

import java.time.LocalDate;
import java.util.List;

/**
 * Contagens de visitas (leitura.visitas_dia), hashes do dia corrente (controle.visita_hash) e origem das visitas
 * (leitura.origens_dia).
 */
public interface VisitPort {

    /**
     * Conta uma página vista no dia e, se o hash ainda não apareceu nesse dia e {@code aceitarVisitaNova}, uma
     * visita.
     *
     * @return true se contou uma visita.
     */
    boolean registrar(LocalDate dia, byte[] hash, boolean aceitarVisitaNova);

    Visits contagens(LocalDate hoje);

    /**
     * Soma uma visita à origem no dia. Se o dia já tem {@code tetoOrigens} origens distintas no tipo e esta não é
     * uma delas, soma em '*' (outras).
     */
    void registrarOrigem(LocalDate dia, String tipo, String origem, int tetoOrigens);

    /** Visits por tipo e origem no período; origens abaixo de {@code minimo} vêm somadas em '*'. */
    List<OriginsAndAccesses.Origin> origens(LocalDate inicio, LocalDate fim, int minimo);

    /** Apaga os hashes de dias anteriores: sem o sal daquele dia, eles não servem para nada. */
    void apagarHashesAntesDe(LocalDate dia);
}
