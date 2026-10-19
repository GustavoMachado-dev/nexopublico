package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.Visitas;

import java.time.LocalDate;

/** Contagens de visitas (leitura.visitas_dia) e hashes do dia corrente (controle.visita_hash). */
public interface VisitaPorta {

    /**
     * Conta uma página vista no dia e, se o hash ainda não apareceu nesse dia, uma visita.
     *
     * @return true se foi a primeira página do navegador no dia (contou uma visita).
     */
    boolean registrar(LocalDate dia, byte[] hash);

    Visitas contagens(LocalDate hoje);

    /** Apaga os hashes de dias anteriores: sem o sal daquele dia, eles não servem para nada. */
    void apagarHashesAntesDe(LocalDate dia);
}
