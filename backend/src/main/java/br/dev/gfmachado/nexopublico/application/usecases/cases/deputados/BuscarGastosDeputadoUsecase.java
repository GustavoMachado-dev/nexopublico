package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.dto.GastosDeputadoFiltroDTO;
import br.dev.gfmachado.nexopublico.application.dto.GastosDeputadoResultadoDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.DeputadoResumo;
import br.dev.gfmachado.nexopublico.core.model.Despesa;
import br.dev.gfmachado.nexopublico.core.model.DespesaAvaliada;
import br.dev.gfmachado.nexopublico.core.model.EstatisticaCategoria;
import br.dev.gfmachado.nexopublico.core.model.GastoCategoria;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.port.DeputadoPorta;
import br.dev.gfmachado.nexopublico.core.port.DespesaPorta;
import br.dev.gfmachado.nexopublico.core.port.ResumoGastosPorta;
import br.dev.gfmachado.nexopublico.core.rule.AvaliacaoGasto;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/**
 * Gastos da cota de um deputado num ano (e mês): totais por categoria, lançamentos paginados com a
 * avaliação "acima do padrão" e a mediana anual da Câmara para comparação.
 */
@Component
public class BuscarGastosDeputadoUsecase implements Usecase<GastosDeputadoFiltroDTO, GastosDeputadoResultadoDTO> {

    private final DeputadoPorta deputados;
    private final DespesaPorta despesas;
    private final ResumoGastosPorta resumos;

    public BuscarGastosDeputadoUsecase(DeputadoPorta deputados, DespesaPorta despesas, ResumoGastosPorta resumos) {
        this.deputados = deputados;
        this.despesas = despesas;
        this.resumos = resumos;
    }

    @Override
    public GastosDeputadoResultadoDTO executar(GastosDeputadoFiltroDTO filtro) {
        // 1. o deputado existe?
        DeputadoResumo deputado = deputados.buscarPorIdCamara(filtro.idCamara())
                .orElseThrow(() -> new RecursoNaoEncontradoException("deputado", filtro.idCamara()));

        // 2. totais por categoria (de leitura.gasto_mensal, já agregado)
        List<GastoCategoria> porCategoria = despesas.totaisPorCategoria(deputado.id(), filtro.ano(), filtro.mes());
        long total = porCategoria.stream().mapToLong(GastoCategoria::totalLiquido).sum();
        int lancamentos = porCategoria.stream().mapToInt(GastoCategoria::lancamentos).sum();

        // 3. lançamentos filtrados e paginados
        Pagina<Despesa> pagina = despesas.listar(filtro.toCriterio(deputado.id()));

        // 4. avaliação de cada lançamento contra a estatística da sua categoria (regra pura do core)
        Map<Integer, EstatisticaCategoria> estatisticas = resumos.estatisticas(filtro.ano());
        List<DespesaAvaliada> avaliadas = AvaliacaoGasto.avaliar(pagina.itens(), estatisticas);

        // 5. mediana da Câmara, só comparável com o ano inteiro
        Long mediana = null;
        if (filtro.mes() == null) {
            OptionalLong m = resumos.medianaGastoAnual(filtro.ano());
            mediana = m.isPresent() ? m.getAsLong() : null;
        }

        return new GastosDeputadoResultadoDTO(
                deputado, filtro.ano(), filtro.mes(), total, lancamentos, mediana, porCategoria,
                despesas.totaisPorMes(deputado.id(), filtro.ano()),
                new Pagina<>(avaliadas, pagina.pagina(), pagina.tamanho(), pagina.total()));
    }
}
