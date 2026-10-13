package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaDeputadosPorta;
import org.springframework.stereotype.Component;

/**
 * Perfil do deputado com as métricas da legislatura e, para dar contexto, as medianas da Câmara e do
 * partido atual na mesma legislatura.
 */
@Component
public class BuscarPerfilDeputadoUsecase implements Usecase<BuscarPerfilDeputadoUsecase.Pedido, DeputadosConsulta.PerfilComparado> {

    /** @param legislatura Null = a última legislatura do deputado. */
    public record Pedido(int id, Integer legislatura) {}

    private final ConsultaDeputadosPorta porta;

    public BuscarPerfilDeputadoUsecase(ConsultaDeputadosPorta porta) {
        this.porta = porta;
    }

    @Override
    public DeputadosConsulta.PerfilComparado executar(Pedido pedido) {
        DeputadosConsulta.Perfil perfil = porta.perfil(pedido.id(), pedido.legislatura())
                .orElseThrow(() -> new RecursoNaoEncontradoException("deputado", pedido.id()));
        DeputadosConsulta.Medianas camara = porta.medianas(perfil.legislatura(), null);
        DeputadosConsulta.Mandato mandato = perfil.mandatoAtual();
        DeputadosConsulta.Medianas partido = mandato != null && mandato.partido() != null
                && mandato.legislatura() == perfil.legislatura()
                ? porta.medianas(perfil.legislatura(), mandato.partido()) : null;
        return new DeputadosConsulta.PerfilComparado(perfil, camara, partido);
    }
}
