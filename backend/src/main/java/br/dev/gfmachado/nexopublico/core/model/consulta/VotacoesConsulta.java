package br.dev.gfmachado.nexopublico.core.model.consulta;

import br.dev.gfmachado.nexopublico.core.model.ResultadoVotacao;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Modelos de consulta de votações. O id da votação é o da Câmara (texto, ex.: "2313792-92"). */
public final class VotacoesConsulta {

    private VotacoesConsulta() {}

    /**
     * @param orgao      Sigla do órgão (ex.: "PLEN").
     * @param apertadas  Só nominais decididas por até 10% dos votos Sim + Não.
     * @param proposicao Id da proposição (objeto ou afetada).
     */
    public record Filtro(LocalDate inicio, LocalDate fim, String orgao, ResultadoVotacao resultado, Boolean nominal,
                         boolean apertadas, Integer proposicao, String busca, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    public record Listagem(String id, LocalDate data, String orgao, String descricao, Refs.ProposicaoRef proposicao,
                           Boolean aprovada, Integer sim, Integer nao, Integer outros, boolean nominal) {}

    public record Orientacao(String bancada, String orientacao) {}

    public record PlacarPartido(String sigla, int sim, int nao, int abstencao, int obstrucao, String orientacao) {}

    public record VotoIndividual(int deputadoId, String nome, String partido, String uf, String voto) {}

    public record Detalhe(String id, LocalDate data, LocalDateTime registro, Refs.OrgaoRef orgao, Integer eventoId,
                          String descricao, Boolean aprovada, Integer sim, Integer nao, Integer outros,
                          boolean nominal, Refs.ProposicaoRef objeto, List<Refs.ProposicaoRef> afetadas,
                          List<Orientacao> orientacoes, List<PlacarPartido> partidos, List<VotoIndividual> votos) {}
}
