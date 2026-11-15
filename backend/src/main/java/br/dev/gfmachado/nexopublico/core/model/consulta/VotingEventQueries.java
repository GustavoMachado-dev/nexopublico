package br.dev.gfmachado.nexopublico.core.model.consulta;

import br.dev.gfmachado.nexopublico.core.model.VotingOutcome;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Modelos de consulta de votações. O id da votação é o da Câmara (texto, ex.: "2313792-92"). */
public final class VotingEventQueries {

    private VotingEventQueries() {}

    /**
     * @param orgao      Sigla do órgão (ex.: "PLEN").
     * @param apertadas  Só nominais decididas por até 10% dos votos Sim + Não.
     * @param proposicao Id da proposição (objeto ou afetada).
     */
    public record Filter(LocalDate inicio, LocalDate fim, String orgao, VotingOutcome resultado, Boolean nominal,
                         boolean apertadas, Integer proposicao, String busca, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    public record Listing(String id, LocalDate data, String orgao, String descricao, Refs.LegislativeProposalRef proposicao,
                           Boolean aprovada, Integer sim, Integer nao, Integer outros, boolean nominal) {}

    public record VotingGuidance(String bancada, String orientacao) {}

    public record PartyVoteTally(String sigla, int sim, int nao, int abstencao, int obstrucao, String orientacao) {}

    public record IndividualVote(int deputadoId, String nome, String partido, String uf, String voto) {}

    public record Detail(String id, LocalDate data, LocalDateTime registro, Refs.LegislativeBodyRef orgao, Integer eventoId,
                          String descricao, Boolean aprovada, Integer sim, Integer nao, Integer outros,
                          boolean nominal, Refs.LegislativeProposalRef objeto, List<Refs.LegislativeProposalRef> afetadas,
                          List<VotingGuidance> orientacoes, List<PartyVoteTally> partidos, List<IndividualVote> votos) {}
}
