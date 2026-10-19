package br.dev.gfmachado.nexopublico.application.usecases.cases.analises;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.rule.AgrupamentoMedoides;
import br.dev.gfmachado.nexopublico.core.rule.EscalonamentoMultidimensional;
import br.dev.gfmachado.nexopublico.core.rule.MatrizConcordancia;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Mapa de proximidade de voto: cada deputado vira um ponto num plano, e quem vota parecido fica perto.
 *
 * Pipeline: matriz de concordância (bitsets) → distâncias (1 − concordância) → escalonamento
 * multidimensional clássico em 2 dimensões. Entram só deputados com votos suficientes para a posição
 * ser confiável: pelo menos 10% das votações (mínimo 20).
 *
 * Sobre as mesmas distâncias (não sobre o plano), agrupa os deputados por k-medoides para k de 2 a
 * {@link #K_MAXIMO_TESTADO} e mede a silhueta de cada k. Só os agrupamentos até {@link #K_MAXIMO_MAPA} vão
 * para o mapa: acima disso as cores dos grupos deixam de ser distinguíveis no gráfico de dispersão.
 */
@Component
public class GerarMapaProximidadeUsecase implements Usecase<Integer, AnalisesConsulta.MapaProximidade> {

    static final int MINIMO_EM_COMUM = 10;
    static final int K_MAXIMO_MAPA = 3;
    static final int K_MAXIMO_TESTADO = 6;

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
            return new AnalisesConsulta.MapaProximidade(legislatura, m.votacoes(), 0, 0, 0, 0, List.of(),
                    List.of(), List.of(), 0, List.of());
        }

        double[][] d = m.distancias(incluidos, MINIMO_EM_COMUM);
        EscalonamentoMultidimensional.Resultado r = EscalonamentoMultidimensional.classico(d, 2);

        List<AnalisesConsulta.Silhueta> silhuetas = new ArrayList<>();
        List<AnalisesConsulta.Agrupamento> agrupamentos = new ArrayList<>();
        List<int[]> rotulos = new ArrayList<>();
        int kMaximo = Math.min(K_MAXIMO_TESTADO, incluidos.length - 1);
        for (int k = 2; k <= kMaximo; k++) {
            AgrupamentoMedoides.Resultado a = AgrupamentoMedoides.agrupar(d, k);
            double s = arredondar(AgrupamentoMedoides.silhueta(d, a.grupos(), k));
            silhuetas.add(new AnalisesConsulta.Silhueta(k, s));
            if (k <= K_MAXIMO_MAPA) {
                rotulos.add(a.grupos());
                agrupamentos.add(new AnalisesConsulta.Agrupamento(k, s, grupos(m, dados, incluidos, a, k)));
            }
        }
        int kSugerido = agrupamentos.stream().max(Comparator.comparingDouble(AnalisesConsulta.Agrupamento::silhueta))
                .map(AnalisesConsulta.Agrupamento::k).orElse(0);

        List<AnalisesConsulta.Ponto> pontos = new ArrayList<>();
        for (int i = 0; i < incluidos.length; i++) {
            int id = m.deputadoNoIndice(incluidos[i]);
            AnalisesConsulta.DeputadoInfo info = dados.deputados().get(id);
            int[] grupos = new int[rotulos.size()];
            for (int a = 0; a < rotulos.size(); a++) grupos[a] = rotulos.get(a)[i];
            pontos.add(new AnalisesConsulta.Ponto(id, info == null ? null : info.nome(),
                    info == null ? null : info.partido(), info == null ? null : info.uf(),
                    arredondar(r.coordenadas()[i][0]), arredondar(r.coordenadas()[i][1]), m.votos(incluidos[i]),
                    grupos));
        }
        return new AnalisesConsulta.MapaProximidade(legislatura, m.votacoes(), pontos.size(),
                arredondar(r.varianciaExplicada()), arredondar(r.variancias()[0]), arredondar(r.variancias()[1]),
                pontos, agrupamentos, silhuetas, kSugerido, partidos(m, dados, incluidos));
    }

    private static List<AnalisesConsulta.Grupo> grupos(MatrizConcordancia m, MatrizVotosLegislatura.Dados dados,
                                                       int[] incluidos, AgrupamentoMedoides.Resultado a, int k) {
        List<List<Integer>> membros = new ArrayList<>();
        for (int g = 0; g < k; g++) membros.add(new ArrayList<>());
        for (int i = 0; i < incluidos.length; i++) membros.get(a.grupos()[i]).add(incluidos[i]);

        List<AnalisesConsulta.Grupo> grupos = new ArrayList<>();
        for (int g = 0; g < k; g++) {
            double[] concordancia = new double[k];
            for (int h = 0; h < k; h++) concordancia[h] = arredondar(concordanciaMedia(m, membros.get(g), membros.get(h)));
            int medoideId = m.deputadoNoIndice(incluidos[a.medoides()[g]]);
            AnalisesConsulta.DeputadoInfo info = dados.deputados().get(medoideId);
            grupos.add(new AnalisesConsulta.Grupo(g, membros.get(g).size(), medoideId,
                    info == null ? null : info.nome(), concordancia));
        }
        return grupos;
    }

    private static List<AnalisesConsulta.ConcordanciaPartido> partidos(MatrizConcordancia m,
                                                                      MatrizVotosLegislatura.Dados dados,
                                                                      int[] incluidos) {
        Map<String, List<Integer>> porPartido = new LinkedHashMap<>();
        for (int i : incluidos) {
            AnalisesConsulta.DeputadoInfo info = dados.deputados().get(m.deputadoNoIndice(i));
            String partido = info == null || info.partido() == null ? "Partido não informado" : info.partido();
            porPartido.computeIfAbsent(partido, p -> new ArrayList<>()).add(i);
        }
        return porPartido.entrySet().stream()
                .filter(e -> e.getValue().size() >= 2)
                .map(e -> new AnalisesConsulta.ConcordanciaPartido(e.getKey(), e.getValue().size(),
                        arredondar(concordanciaMedia(m, e.getValue(), e.getValue()))))
                .sorted(Comparator.comparingInt(AnalisesConsulta.ConcordanciaPartido::deputados).reversed())
                .toList();
    }

    /** Média da concordância entre pares distintos (um de cada lista), ignorando pares com poucas votações em comum. */
    private static double concordanciaMedia(MatrizConcordancia m, List<Integer> a, List<Integer> b) {
        double soma = 0;
        int pares = 0;
        for (int i : a) {
            for (int j : b) {
                if (i == j) continue;
                double c = m.concordancia(i, j, MINIMO_EM_COMUM);
                if (Double.isNaN(c)) continue;
                soma += c;
                pares++;
            }
        }
        return pares == 0 ? Double.NaN : soma / pares;
    }

    private static double arredondar(double v) {
        return Double.isNaN(v) ? v : Math.round(v * 10_000) / 10_000.0;
    }
}
