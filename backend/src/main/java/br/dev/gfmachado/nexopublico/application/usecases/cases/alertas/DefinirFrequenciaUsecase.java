package br.dev.gfmachado.nexopublico.application.usecases.cases.alertas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.FrequenciaAlertas;
import br.dev.gfmachado.nexopublico.core.port.conta.SeguimentoPorta;
import org.springframework.stereotype.Component;

@Component
public class DefinirFrequenciaUsecase implements Usecase<DefinirFrequenciaUsecase.Pedido, Void> {

    public record Pedido(long usuarioId, String frequencia) {}

    private final SeguimentoPorta seguimentos;

    public DefinirFrequenciaUsecase(SeguimentoPorta seguimentos) {
        this.seguimentos = seguimentos;
    }

    @Override
    public Void executar(Pedido p) {
        FrequenciaAlertas f;
        try {
            f = FrequenciaAlertas.valueOf(p.frequencia() == null ? "" : p.frequencia().strip().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new DadoInvalidoException("frequencia", "Selecione a frequência.");
        }
        seguimentos.definirFrequencia(p.usuarioId(), f);
        return null;
    }
}
