package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.dto.GastosDeputadoFiltroDTO;
import br.dev.gfmachado.nexopublico.application.dto.GastosDeputadoResultadoDTO;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.CriterioDespesas;
import br.dev.gfmachado.nexopublico.core.model.DeputadoResumo;
import br.dev.gfmachado.nexopublico.core.model.Despesa;
import br.dev.gfmachado.nexopublico.core.model.EstatisticaCategoria;
import br.dev.gfmachado.nexopublico.core.model.GastoCategoria;
import br.dev.gfmachado.nexopublico.core.model.LancamentoCota;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.port.DespesaPorta;
import br.dev.gfmachado.nexopublico.core.port.ResumoGastosPorta;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.IntConsumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pipeline de leitura com portas simuladas: sem banco, sem Spring. */
class BuscarGastosDeputadoUsecaseTest {

    private static final DeputadoResumo DEPUTADO = new DeputadoResumo(10, 62881, "Fulano");

    private CriterioDespesas criterioRecebido;

    private final DespesaPorta despesas = new DespesaPorta() {
        @Override public Pagina<Despesa> buscar(CriterioDespesas c) {
            criterioRecebido = c;
            return new Pagina<>(List.of(despesa(1, 5_000), despesa(2, 90_000)), c.pagina(), c.tamanho(), 42);
        }
        @Override public List<GastoCategoria> totaisPorCategoria(int deputadoId, int ano, Integer mes) {
            return List.of(new GastoCategoria(3, "COMBUSTÍVEIS", 95_000, 2), new GastoCategoria(4, "TELEFONIA", 1_000, 1));
        }
        @Override public List<Long> totaisPorMes(int deputadoId, int ano) {
            return List.of(0L, 0L, 0L, 0L, 0L, 0L, 96_000L, 0L, 0L, 0L, 0L, 0L);
        }
        @Override public int substituirAno(int ano, Stream<LancamentoCota> l, int cargaId, IntConsumer v) { throw new UnsupportedOperationException(); }
        @Override public Map<Integer, long[]> valoresPorCategoria(int ano) { throw new UnsupportedOperationException(); }
    };

    private final ResumoGastosPorta resumos = new ResumoGastosPorta() {
        @Override public Map<Integer, EstatisticaCategoria> estatisticas(int ano) {
            return Map.of(3, new EstatisticaCategoria(3, 1000, 5_000, 1_000, 9_000));
        }
        @Override public OptionalLong medianaGastoAnual(int ano) { return OptionalLong.of(300_000); }
        @Override public void recalcularAno(int ano, Collection<EstatisticaCategoria> e) { throw new UnsupportedOperationException(); }
    };

    private final BuscarGastosDeputadoUsecase usecase = new BuscarGastosDeputadoUsecase(
            id -> id == 62881 ? Optional.of(DEPUTADO) : Optional.empty(), despesas, resumos);

    private static Despesa despesa(long id, long valor) {
        return new Despesa(id, 2024, 7, LocalDate.of(2024, 7, 1), 3, "COMBUSTÍVEIS", "Posto", "1", "n",
                valor, 0, valor, null);
    }

    @Test
    void montaTotaisPaginaEAvaliacao() {
        GastosDeputadoResultadoDTO r = usecase.executar(new GastosDeputadoFiltroDTO(62881, 2024, null, null, 2, 20));

        assertThat(criterioRecebido).isEqualTo(new CriterioDespesas(10, 2024, null, null, 2, 20));
        assertThat(r.totalLiquido()).isEqualTo(96_000);
        assertThat(r.lancamentos()).isEqualTo(3);
        assertThat(r.medianaCamaraAnual()).isEqualTo(300_000);
        assertThat(r.lancamentosPagina().total()).isEqualTo(42);
        assertThat(r.lancamentosPagina().itens())
                .extracting(d -> d.acimaDoPadrao())
                .containsExactly(false, true);
    }

    @Test
    void comFiltroDeMesNaoComparaComMedianaAnual() {
        GastosDeputadoResultadoDTO r = usecase.executar(new GastosDeputadoFiltroDTO(62881, 2024, 7, null, 1, 20));
        assertThat(r.medianaCamaraAnual()).isNull();
    }

    @Test
    void deputadoInexistente() {
        assertThatThrownBy(() -> usecase.executar(new GastosDeputadoFiltroDTO(1, 2024, null, null, 1, 20)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
