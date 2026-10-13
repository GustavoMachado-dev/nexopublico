package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.ComportamentoVotos;
import br.dev.gfmachado.nexopublico.core.model.OrientacaoBancada;
import br.dev.gfmachado.nexopublico.core.model.VotoNominal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Fidelidade partidária, alinhamento com o governo e placar por partido, em uma passada sobre os votos.
 *
 *   fidelidade  = votos iguais à orientação do partido ÷ votos em que o partido orientou Sim ou Não
 *   alinhamento = votos iguais à orientação do Governo ÷ votos em que o Governo orientou Sim ou Não
 *
 * Só votações do Plenário entram em fidelidade e alinhamento (orientações só existem lá). "Artigo 17"
 * (Presidente da Câmara, que não vota) é ignorado. O placar por partido usa todas as votações nominais.
 */
public final class CalculoComportamento {

    static final String GOVERNO = "Governo";

    private CalculoComportamento() {}

    public static ComportamentoVotos calcular(List<VotoNominal> votos, List<OrientacaoBancada> orientacoes) {
        Map<Integer, Map<String, String>> porVotacao = orientacoes.stream().collect(Collectors.groupingBy(
                OrientacaoBancada::votacaoId,
                Collectors.toMap(OrientacaoBancada::sigla, OrientacaoBancada::opcao, (a, b) -> a)));

        Map<Integer, int[]> deputados = new HashMap<>();          // [orientPartido, fieis, orientGov, alinhados]
        Map<Long, int[]> placares = new HashMap<>();              // chave (votação, partido) → [sim, não, abst, obstr]
        Map<Long, String> orientacaoDoPlacar = new HashMap<>();
        Map<String, Optional<String>> cacheBancada = new HashMap<>();
        int votosPlenario = 0;
        int votosComBancada = 0;

        for (VotoNominal v : votos) {
            Map<String, String> bancadas = porVotacao.getOrDefault(v.votacaoId(), Map.of());
            Optional<String> bancada = bancadas.isEmpty() || v.siglaPartido() == null ? Optional.empty()
                    : cacheBancada.computeIfAbsent(v.siglaPartido() + "|" + String.join(",", bancadas.keySet()),
                            k -> ResolucaoBancada.bancadaDoPartido(v.siglaPartido(), bancadas.keySet()));
            String orientacaoPartido = bancada.map(bancadas::get).orElse(null);

            if (v.partidoId() != null) {
                long chave = ((long) v.votacaoId() << 32) | v.partidoId();
                int[] p = placares.computeIfAbsent(chave, k -> new int[4]);
                switch (v.opcao()) {
                    case "Sim" -> p[0]++;
                    case "Não" -> p[1]++;
                    case "Abstenção" -> p[2]++;
                    case "Obstrução" -> p[3]++;
                    default -> { }
                }
                if (orientacaoPartido != null) orientacaoDoPlacar.putIfAbsent(chave, orientacaoPartido);
            }

            if (!v.plenario() || "Artigo 17".equals(v.opcao())) continue;
            votosPlenario++;
            if (bancada.isPresent()) votosComBancada++;

            int[] d = deputados.computeIfAbsent(v.deputadoId(), k -> new int[4]);
            if (simOuNao(orientacaoPartido)) {
                d[0]++;
                if (orientacaoPartido.equals(v.opcao())) d[1]++;
            }
            String orientacaoGoverno = bancadas.get(GOVERNO);
            if (simOuNao(orientacaoGoverno)) {
                d[2]++;
                if (orientacaoGoverno.equals(v.opcao())) d[3]++;
            }
        }

        List<ComportamentoVotos.Deputado> listaDeputados = new ArrayList<>();
        deputados.forEach((id, d) -> listaDeputados.add(new ComportamentoVotos.Deputado(id, d[0], d[1], d[2], d[3])));
        List<ComportamentoVotos.PlacarPartido> listaPlacares = new ArrayList<>();
        placares.forEach((chave, p) -> listaPlacares.add(new ComportamentoVotos.PlacarPartido(
                (int) (chave >>> 32), (int) (chave & 0xFFFFFFFFL), p[0], p[1], p[2], p[3],
                orientacaoDoPlacar.get(chave))));
        return new ComportamentoVotos(listaDeputados, listaPlacares, votosPlenario, votosComBancada);
    }

    private static boolean simOuNao(String opcao) {
        return "Sim".equals(opcao) || "Não".equals(opcao);
    }
}
