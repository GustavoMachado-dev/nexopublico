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

    int start(NewDataLoad carga);

    void complete(int cargaId, int linhasLidas, int linhasGravadas);

    /** @param colunas Cabeçalho recebido; @param aviso diferença que não impediu a carga, ou null. */
    void complete(int cargaId, int linhasLidas, int linhasGravadas, List<String> colunas, String aviso);

    void markFailed(int cargaId, String erro);

    /** A validação recusou o arquivo; nada dele foi gravado. */
    void reject(int cargaId, DataLoadRejectedException.Reason motivo, String mensagem);

    /** Última carga concluída do recurso a partir da mesma origem (URL), se houver. */
    Optional<LatestDataLoad> lastCompleted(String recurso, String origem);

    /**
     * @param versaoMapeamento Versão dos scripts ou do conversor usada naquela carga.
     * @param colunas          Cabeçalho recebido (null em cargas anteriores à validação).
     */
    record LatestDataLoad(byte[] hash, int versaoMapeamento, Integer linhasLidas, Integer linhasGravadas,
                       List<String> colunas) {

        /** Base da validação da próxima carga, se esta tiver os números necessários. */
        public Optional<DataLoadValidation.Previous> forValidation(int currentVersion) {
            if (linhasLidas == null || linhasGravadas == null) return Optional.empty();
            return Optional.of(new DataLoadValidation.Previous(linhasLidas, linhasGravadas, versaoMapeamento == currentVersion,
                    colunas));
        }
    }
}
