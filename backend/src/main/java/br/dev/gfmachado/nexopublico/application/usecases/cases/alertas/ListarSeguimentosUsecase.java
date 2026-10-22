package br.dev.gfmachado.nexopublico.application.usecases.cases.alertas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.FrequenciaAlertas;
import br.dev.gfmachado.nexopublico.core.model.Seguimento;
import br.dev.gfmachado.nexopublico.core.port.conta.SeguimentoPorta;
import org.springframework.stereotype.Component;

import java.util.List;

/** O que a conta segue e a frequência dos alertas. */
@Component
public class ListarSeguimentosUsecase implements Usecase<Long, ListarSeguimentosUsecase.Seguindo> {

    public record Seguindo(FrequenciaAlertas frequencia, List<Seguimento> itens, int maximo) {}

    private final SeguimentoPorta seguimentos;

    public ListarSeguimentosUsecase(SeguimentoPorta seguimentos) {
        this.seguimentos = seguimentos;
    }

    @Override
    public Seguindo executar(Long usuarioId) {
        return new Seguindo(seguimentos.frequencia(usuarioId), seguimentos.listar(usuarioId), SeguirUsecase.MAXIMO);
    }
}
