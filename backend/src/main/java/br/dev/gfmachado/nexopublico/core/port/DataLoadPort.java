package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.model.NewDataLoad;
import br.dev.gfmachado.nexopublico.core.rule.DataLoadValidation;

import java.util.List;
import java.util.Optional;

/**
 * Registro das cargas (controle.carga). Cada operação é gravada na sua própria transação, para que
 * uma falha na carga ainda deixe registrado que ela falhou.
 */
public interface DataLoadPort {

    int start(NewDataLoad load);

    void complete(int loadId, int rowsRead, int rowsWritten);

    /** @param columns Cabeçalho recebido; @param warning diferença que não impediu a carga, ou null. */
    void complete(int loadId, int rowsRead, int rowsWritten, List<String> columns, String warning);

    void markFailed(int loadId, String error);

    /** A validação recusou o arquivo; nada dele foi gravado. */
    void reject(int loadId, DataLoadRejectedException.Reason reason, String message);

    /** Última carga concluída do recurso a partir da mesma origem (URL), se houver. */
    Optional<LatestDataLoad> lastCompleted(String resource, String origin);

    /**
     * @param mappingVersion Versão dos scripts ou do conversor usada naquela carga.
     * @param columns          Cabeçalho recebido (null em cargas anteriores à validação).
     */
    record LatestDataLoad(byte[] hash, int mappingVersion, Integer rowsRead, Integer rowsWritten,
                       List<String> columns) {

        /** Base da validação da próxima carga, se esta tiver os números necessários. */
        public Optional<DataLoadValidation.Previous> forValidation(int currentVersion) {
            if (rowsRead == null || rowsWritten == null) return Optional.empty();
            return Optional.of(new DataLoadValidation.Previous(rowsRead, rowsWritten, mappingVersion == currentVersion,
                    columns));
        }
    }
}
