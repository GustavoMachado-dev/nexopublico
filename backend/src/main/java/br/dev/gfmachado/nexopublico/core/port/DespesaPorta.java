package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.CriterioDespesas;
import br.dev.gfmachado.nexopublico.core.model.Despesa;
import br.dev.gfmachado.nexopublico.core.model.GastoCategoria;
import br.dev.gfmachado.nexopublico.core.model.LancamentoCota;
import br.dev.gfmachado.nexopublico.core.model.Pagina;

import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.stream.Stream;

public interface DespesaPorta {

    /**
     * Lançamentos de um deputado, filtrados e paginados, mais recentes primeiro pela competência (mês da
     * cota); a nota pode ter sido emitida em outro mês.
     */
    Pagina<Despesa> listar(CriterioDespesas criterio);

    /** Total por categoria de um deputado no ano (e mês, se informado). */
    List<GastoCategoria> totaisPorCategoria(int deputadoId, int ano, Integer mes);

    /** Gasto líquido (centavos) de cada mês do ano, de janeiro a dezembro (12 valores; 0 nos meses sem gasto). */
    List<Long> totaisPorMes(int deputadoId, int ano);

    /**
     * Substitui todos os lançamentos do ano pelos informados, numa transação. Cria deputados,
     * categorias e fornecedores que ainda não existem e resolve a sigla do partido.
     * Os lançamentos são consumidos em fluxo, sem carregar o ano inteiro na memória.
     *
     * @param antesDeConfirmar Recebe a quantidade gravada antes do commit; se lançar exceção, a transação é
     *                         desfeita e o ano continua como estava.
     * @return quantidade de lançamentos gravados.
     */
    int substituirAno(int ano, Stream<LancamentoCota> lancamentos, int cargaId, IntConsumer antesDeConfirmar);

    /** Valores líquidos do ano agrupados por categoria (id → valores em centavos). */
    Map<Integer, long[]> valoresPorCategoria(int ano);
}
