package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;

import java.time.Duration;

/**
 * Result de uma carga.
 *
 * @param loadId         Row de controle.carga; null quando nada foi gravado (sem mudanças, indisponível).
 * @param reference      Ano ou legislatura da carga; null para arquivos únicos.
 * @param rowsIgnored Lidas mas não gravadas (ex.: lançamentos de lideranças, sem deputado).
 * @param error            Message quando a situação é FALHOU ou RECUSADA (com o motivo).
 */
public record DataLoadResultDTO(
        Integer  loadId,
        String   resource,
        Integer  reference,
        Situation situation,
        int      rowsRead,
        int      rowsWritten,
        int      rowsIgnored,
        Duration duration,
        String   error
) {

    public enum Situation {
        CONCLUIDA,
        /** O arquivo é idêntico ao da última carga concluída; nada foi regravado. */
        SEM_MUDANCAS,
        /** O arquivo ainda não existe (ex.: ano sem dados). */
        INDISPONIVEL,
        FALHOU,
        /** O arquivo não passou na validação (formato ou sanidade); a carga foi desfeita e o banco não mudou. */
        RECUSADA
    }

    public static DataLoadResultDTO completed(int loadId, String resource, Integer reference, int readRows, int writtenRows,
                                              int ignoredItems, Duration duration) {
        return new DataLoadResultDTO(loadId, resource, reference, Situation.CONCLUIDA, readRows, writtenRows, ignoredItems,
                duration, null);
    }

    public static DataLoadResultDTO unchanged(String resource, Integer reference, Duration duration) {
        return new DataLoadResultDTO(null, resource, reference, Situation.SEM_MUDANCAS, 0, 0, 0, duration, null);
    }

    public static DataLoadResultDTO unavailable(String resource, Integer reference, Duration duration) {
        return new DataLoadResultDTO(null, resource, reference, Situation.INDISPONIVEL, 0, 0, 0, duration, null);
    }

    public static DataLoadResultDTO rejected(int loadId, String resource, Integer reference, Duration duration,
                                             DataLoadRejectedException e) {
        return new DataLoadResultDTO(loadId, resource, reference, Situation.RECUSADA, 0, 0, 0, duration,
                e.reason() + ": " + e.getMessage());
    }

    public static DataLoadResultDTO failed(Integer loadId, String resource, Integer reference, Duration duration,
                                           String error) {
        return new DataLoadResultDTO(loadId, resource, reference, Situation.FALHOU, 0, 0, 0, duration, error);
    }
}
