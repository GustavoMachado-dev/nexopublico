package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.exception.CargaRecusadaException;
import br.dev.gfmachado.nexopublico.core.model.NovaCarga;
import br.dev.gfmachado.nexopublico.core.rule.ValidacaoCarga;

import java.util.List;
import java.util.Optional;

/**
 * Registro das cargas (controle.carga). Cada operação é gravada na sua própria transação, para que
 * uma falha na carga ainda deixe registrado que ela falhou.
 */
public interface CargaPorta {

    int iniciar(NovaCarga carga);

    void concluir(int cargaId, int linhasLidas, int linhasGravadas);

    /** @param colunas Cabeçalho recebido; @param aviso diferença que não impediu a carga, ou null. */
    void concluir(int cargaId, int linhasLidas, int linhasGravadas, List<String> colunas, String aviso);

    void falhar(int cargaId, String erro);

    /** A validação recusou o arquivo; nada dele foi gravado. */
    void recusar(int cargaId, CargaRecusadaException.Motivo motivo, String mensagem);

    /** Última carga concluída do recurso a partir da mesma origem (URL), se houver. */
    Optional<UltimaCarga> ultimaConcluida(String recurso, String origem);

    /**
     * @param versaoMapeamento Versão dos scripts ou do conversor usada naquela carga.
     * @param colunas          Cabeçalho recebido (null em cargas anteriores à validação).
     */
    record UltimaCarga(byte[] hash, int versaoMapeamento, Integer linhasLidas, Integer linhasGravadas,
                       List<String> colunas) {

        /** Base da validação da próxima carga, se esta tiver os números necessários. */
        public Optional<ValidacaoCarga.Anterior> paraValidacao(int versaoAtual) {
            if (linhasLidas == null || linhasGravadas == null) return Optional.empty();
            return Optional.of(new ValidacaoCarga.Anterior(linhasLidas, linhasGravadas, versaoMapeamento == versaoAtual,
                    colunas));
        }
    }
}
