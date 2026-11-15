package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.VotingBehavior;
import br.dev.gfmachado.nexopublico.core.model.CaucusVotingGuidance;
import br.dev.gfmachado.nexopublico.core.model.RollCallVote;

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
public final class VotingBehaviorCalculation {

    static final String GOVERNMENT = "Governo";

    private VotingBehaviorCalculation() {}

    public static VotingBehavior calculate(List<RollCallVote> votos, List<CaucusVotingGuidance> orientacoes) {
        Map<Integer, Map<String, String>> byVotingEvent = orientacoes.stream().collect(Collectors.groupingBy(
                CaucusVotingGuidance::votacaoId,
                Collectors.toMap(CaucusVotingGuidance::sigla, CaucusVotingGuidance::option, (a, b) -> a)));

        Map<Integer, int[]> deputados = new HashMap<>();          // [orientPartido, fieis, orientGov, alinhados]
        Map<Long, int[]> scores = new HashMap<>();              // chave (votação, partido) → [sim, não, abst, obstr]
        Map<Long, String> scoreGuidance = new HashMap<>();
        Map<String, Optional<String>> caucusCache = new HashMap<>();
        int plenaryVotes = 0;
        int votesWithCaucus = 0;

        for (RollCallVote v : votos) {
            Map<String, String> caucuses = byVotingEvent.getOrDefault(v.votacaoId(), Map.of());
            Optional<String> bancada = caucuses.isEmpty() || v.siglaPartido() == null ? Optional.empty()
                    : caucusCache.computeIfAbsent(v.siglaPartido() + "|" + String.join(",", caucuses.keySet()),
                            k -> CaucusResolution.partyCaucus(v.siglaPartido(), caucuses.keySet()));
            String orientacaoPartido = bancada.map(caucuses::get).orElse(null);

            if (v.partidoId() != null) {
                long chave = ((long) v.votacaoId() << 32) | v.partidoId();
                int[] p = scores.computeIfAbsent(chave, k -> new int[4]);
                switch (v.option()) {
                    case "Sim" -> p[0]++;
                    case "Não" -> p[1]++;
                    case "Abstenção" -> p[2]++;
                    case "Obstrução" -> p[3]++;
                    default -> { }
                }
                if (orientacaoPartido != null) scoreGuidance.putIfAbsent(chave, orientacaoPartido);
            }

            if (!v.plenary() || "Artigo 17".equals(v.option())) continue;
            plenaryVotes++;
            if (bancada.isPresent()) votesWithCaucus++;

            int[] d = deputados.computeIfAbsent(v.deputadoId(), k -> new int[4]);
            if (yesOrNo(orientacaoPartido)) {
                d[0]++;
                if (orientacaoPartido.equals(v.option())) d[1]++;
            }
            String orientacaoGoverno = caucuses.get(GOVERNMENT);
            if (yesOrNo(orientacaoGoverno)) {
                d[2]++;
                if (orientacaoGoverno.equals(v.option())) d[3]++;
            }
        }

        List<VotingBehavior.Deputy> deputyList = new ArrayList<>();
        deputados.forEach((id, d) -> deputyList.add(new VotingBehavior.Deputy(id, d[0], d[1], d[2], d[3])));
        List<VotingBehavior.PartyVoteTally> scoreList = new ArrayList<>();
        scores.forEach((chave, p) -> scoreList.add(new VotingBehavior.PartyVoteTally(
                (int) (chave >>> 32), (int) (chave & 0xFFFFFFFFL), p[0], p[1], p[2], p[3],
                scoreGuidance.get(chave))));
        return new VotingBehavior(deputyList, scoreList, plenaryVotes, votesWithCaucus);
    }

    private static boolean yesOrNo(String option) {
        return "Sim".equals(option) || "Não".equals(option);
    }
}
