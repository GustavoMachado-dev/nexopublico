package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.Follow;

import java.time.LocalDate;
import java.util.List;

/** Novidades na base depois das marcas de um item seguido (docs/spec-contas-ia-infra.md, 4.3). */
public interface NewsPort {

    /**
     * Um fato novo, já em texto.
     *
     * @param caminho Página do site com o fato (ex.: "/votacoes/2355879-47").
     */
    record NewsItem(LocalDate data, String texto, String caminho) {}

    /**
     * Novidades do item e as marcas que as cobrem. Só fatos com data a partir de {@code desde}: uma carga de anos
     * antigos cria linhas novas, mas não é novidade para quem segue.
     */
    record Result(List<NewsItem> novidades, int marcaVotacao, int marcaProposicao, int marcaTramitacao) {}

    Result buscar(Follow seguimento, LocalDate desde, int limite);
}
