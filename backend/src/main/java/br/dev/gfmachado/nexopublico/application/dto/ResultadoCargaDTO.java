package br.dev.gfmachado.nexopublico.application.dto;

import java.time.Duration;

/**
 * Resultado de uma carga.
 *
 * @param cargaId         Linha de controle.carga; null quando nada foi gravado (sem mudanças, indisponível).
 * @param referencia      Ano ou legislatura da carga; null para arquivos únicos.
 * @param linhasIgnoradas Lidas mas não gravadas (ex.: lançamentos de lideranças, sem deputado).
 * @param erro            Mensagem quando a situação é FALHOU.
 */
public record ResultadoCargaDTO(
        Integer  cargaId,
        String   recurso,
        Integer  referencia,
        Situacao situacao,
        int      linhasLidas,
        int      linhasGravadas,
        int      linhasIgnoradas,
        Duration duracao,
        String   erro
) {

    public enum Situacao {
        CONCLUIDA,
        /** O arquivo é idêntico ao da última carga concluída; nada foi regravado. */
        SEM_MUDANCAS,
        /** O arquivo ainda não existe (ex.: ano sem dados). */
        INDISPONIVEL,
        FALHOU
    }

    public static ResultadoCargaDTO concluida(int cargaId, String recurso, Integer referencia, int lidas, int gravadas,
                                              int ignoradas, Duration duracao) {
        return new ResultadoCargaDTO(cargaId, recurso, referencia, Situacao.CONCLUIDA, lidas, gravadas, ignoradas,
                duracao, null);
    }

    public static ResultadoCargaDTO semMudancas(String recurso, Integer referencia, Duration duracao) {
        return new ResultadoCargaDTO(null, recurso, referencia, Situacao.SEM_MUDANCAS, 0, 0, 0, duracao, null);
    }

    public static ResultadoCargaDTO indisponivel(String recurso, Integer referencia, Duration duracao) {
        return new ResultadoCargaDTO(null, recurso, referencia, Situacao.INDISPONIVEL, 0, 0, 0, duracao, null);
    }

    public static ResultadoCargaDTO falhou(Integer cargaId, String recurso, Integer referencia, Duration duracao,
                                           String erro) {
        return new ResultadoCargaDTO(cargaId, recurso, referencia, Situacao.FALHOU, 0, 0, 0, duracao, erro);
    }
}
