package br.dev.gfmachado.nexopublico.application.usecases.cases.analises;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaAnalisesPorta;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Órgãos onde as proposições ficam mais tempo paradas: mediana e percentil 90 dos dias de cada passagem
 * encerrada no ano. Por padrão considera só os tipos que podem virar lei.
 */
@Component
public class CalcularGargalosUsecase implements Usecase<CalcularGargalosUsecase.Pedido, List<AnalisesConsulta.Gargalo>> {

    public record Pedido(int ano, List<String> tipos, int minimoPassagens) {}

    static final List<String> TIPOS_PADRAO = List.of("PL", "PLP", "PEC", "MPV", "PDL");

    private final ConsultaAnalisesPorta porta;

    public CalcularGargalosUsecase(ConsultaAnalisesPorta porta) {
        this.porta = porta;
    }

    @Override
    public List<AnalisesConsulta.Gargalo> executar(Pedido pedido) {
        List<String> tipos = pedido.tipos() == null || pedido.tipos().isEmpty() ? TIPOS_PADRAO : pedido.tipos();
        return porta.gargalos(pedido.ano(), tipos, pedido.minimoPassagens());
    }
}
