package br.dev.gfmachado.nexopublico.application.usecases.cases.analises;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.rule.EscalonamentoMultidimensional;
import br.dev.gfmachado.nexopublico.core.rule.MatrizConcordancia;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Mapa de proximidade de voto: cada deputado vira um ponto num plano, e quem vota parecido fica perto.
 *
 * Pipeline: matriz de concordância (bitsets) → distâncias (1 − concordância) → escalonamento
 * multidimensional clássico em 2 dimensões. Entram só deputados com votos suficientes para a posição
 * ser confiável: pelo menos 10% das votações (mínimo 20).
 */
@Component
public class GerarMapaProximidadeUsecase implements Usecase<Integer, AnalisesConsulta.MapaProximidade> {

    static final int MINIMO_EM_COMUM = 10;

    private final MatrizVotosLegislatura matrizes;

    public GerarMapaProximidadeUsecase(MatrizVotosLegislatura matrizes) {
        this.matrizes = matrizes;
    }

    @Override
    public AnalisesConsulta.MapaProximidade executar(Integer legislatura) {
        MatrizVotosLegislatura.Dados dados = matrizes.carregar(legislatura);
        MatrizConcordancia m = dados.matriz();
        int minimoVotos = Math.max(20, m.votacoes() / 10);
        int[] incluidos = IntStream.range(0, m.deputados()).filter(i -> m.votos(i) >= minimoVotos).toArray();
        if (incluidos.length < 3) {
            return new AnalisesConsulta.MapaProximidade(legislatura, m.votacoes(), 0, 0, List.of());
        }

        EscalonamentoMultidimensional.Resultado r =
                EscalonamentoMultidimensional.classico(m.distancias(incluidos, MINIMO_EM_COMUM), 2);

        List<AnalisesConsulta.Ponto> pontos = new ArrayList<>();
        for (int k = 0; k < incluidos.length; k++) {
            int id = m.deputadoNoIndice(incluidos[k]);
            AnalisesConsulta.DeputadoInfo info = dados.deputados().get(id);
            pontos.add(new AnalisesConsulta.Ponto(id, info == null ? null : info.nome(),
                    info == null ? null : info.partido(), info == null ? null : info.uf(),
                    arredondar(r.coordenadas()[k][0]), arredondar(r.coordenadas()[k][1]), m.votos(incluidos[k])));
        }
        return new AnalisesConsulta.MapaProximidade(legislatura, m.votacoes(), pontos.size(),
                Math.round(r.varianciaExplicada() * 1000) / 1000.0, pontos);
    }

    private static double arredondar(double v) {
        return Math.round(v * 10_000) / 10_000.0;
    }
}
