package br.dev.gfmachado.nexopublico.core.port.conta;

import br.dev.gfmachado.nexopublico.core.model.Seguimento;

import java.time.LocalDate;
import java.util.List;

/** Novidades na base depois das marcas de um item seguido (docs/spec-contas-ia-infra.md, 4.3). */
public interface NovidadesPorta {

    /**
     * Um fato novo, já em texto.
     *
     * @param caminho Página do site com o fato (ex.: "/votacoes/2355879-47").
     */
    record Novidade(LocalDate data, String texto, String caminho) {}

    /**
     * Novidades do item e as marcas que as cobrem. Só fatos com data a partir de {@code desde}: uma carga de anos
     * antigos cria linhas novas, mas não é novidade para quem segue.
     */
    record Resultado(List<Novidade> novidades, int marcaVotacao, int marcaProposicao, int marcaTramitacao) {}

    Resultado buscar(Seguimento seguimento, LocalDate desde, int limite);
}
