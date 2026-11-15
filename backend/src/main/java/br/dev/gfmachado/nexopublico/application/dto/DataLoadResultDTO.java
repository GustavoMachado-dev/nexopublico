package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;

import java.time.Duration;

/**
 * Result de uma carga.
 *
 * @param cargaId         Row de controle.carga; null quando nada foi gravado (sem mudanças, indisponível).
 * @param referencia      Ano ou legislatura da carga; null para arquivos únicos.
 * @param linhasIgnoradas Lidas mas não gravadas (ex.: lançamentos de lideranças, sem deputado).
 * @param erro            Message quando a situação é FALHOU ou RECUSADA (com o motivo).
 */
public record DataLoadResultDTO(
        Integer  cargaId,
        String   recurso,
        Integer  referencia,
        Situation situacao,
        int      linhasLidas,
        int      linhasGravadas,
        int      linhasIgnoradas,
        Duration duracao,
        String   erro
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

    public static DataLoadResultDTO concluida(int cargaId, String recurso, Integer referencia, int lidas, int gravadas,
                                              int ignoradas, Duration duracao) {
        return new DataLoadResultDTO(cargaId, recurso, referencia, Situation.CONCLUIDA, lidas, gravadas, ignoradas,
                duracao, null);
    }

    public static DataLoadResultDTO semMudancas(String recurso, Integer referencia, Duration duracao) {
        return new DataLoadResultDTO(null, recurso, referencia, Situation.SEM_MUDANCAS, 0, 0, 0, duracao, null);
    }

    public static DataLoadResultDTO indisponivel(String recurso, Integer referencia, Duration duracao) {
        return new DataLoadResultDTO(null, recurso, referencia, Situation.INDISPONIVEL, 0, 0, 0, duracao, null);
    }

    public static DataLoadResultDTO recusada(int cargaId, String recurso, Integer referencia, Duration duracao,
                                             DataLoadRejectedException e) {
        return new DataLoadResultDTO(cargaId, recurso, referencia, Situation.RECUSADA, 0, 0, 0, duracao,
                e.motivo() + ": " + e.getMessage());
    }

    public static DataLoadResultDTO falhou(Integer cargaId, String recurso, Integer referencia, Duration duracao,
                                           String erro) {
        return new DataLoadResultDTO(cargaId, recurso, referencia, Situation.FALHOU, 0, 0, 0, duracao, erro);
    }
}
