package br.dev.gfmachado.nexopublico.core.exception;

/**
 * O arquivo da Câmara não passou na validação e a carga foi desfeita: o banco continua com a última carga boa.
 * Lançada dentro da transação da carga, para que o rollback aconteça antes de qualquer gravação valer.
 */
public class CargaRecusadaException extends RuntimeException {

    public enum Motivo {
        /** Faltam colunas que os scripts de carga usam: a Câmara mudou o formato do arquivo. */
        FORMATO,
        /** O arquivo veio vazio, encolheu demais ou teve linhas demais descartadas na conversão. */
        SANIDADE
    }

    private final Motivo motivo;

    public CargaRecusadaException(Motivo motivo, String mensagem) {
        super(mensagem);
        this.motivo = motivo;
    }

    public Motivo motivo() { return motivo; }
}
