package br.dev.gfmachado.nexopublico.application.usecases.cases.referencias;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaReferenciasPorta;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Busca única do cabeçalho: deputados, proposições (por texto ou pela identificação, ex.: "PL 1234/2024"),
 * partidos, órgãos, frentes e fornecedores. Textos com menos de 2 caracteres não buscam nada.
 */
@Component
public class BuscaGlobalUsecase implements Usecase<BuscaGlobalUsecase.Pedido, ReferenciasConsulta.BuscaGlobal> {

    public record Pedido(String texto, int limite) {}

    static final int MINIMO = 2;

    private final ConsultaReferenciasPorta porta;

    public BuscaGlobalUsecase(ConsultaReferenciasPorta porta) {
        this.porta = porta;
    }

    @Override
    public ReferenciasConsulta.BuscaGlobal executar(Pedido pedido) {
        if (pedido.texto() == null || pedido.texto().strip().length() < MINIMO) {
            return new ReferenciasConsulta.BuscaGlobal(List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        }
        return porta.pesquisar(pedido.texto().strip(), pedido.limite());
    }
}
