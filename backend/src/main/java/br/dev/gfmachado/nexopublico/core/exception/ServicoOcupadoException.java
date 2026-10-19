package br.dev.gfmachado.nexopublico.core.exception;

/** Todas as vagas para consultas pesadas estão ocupadas; tente de novo em instantes. */
public class ServicoOcupadoException extends RuntimeException {

    public ServicoOcupadoException() {
        super("O servidor está calculando outras análises. Tente de novo em instantes.");
    }
}
