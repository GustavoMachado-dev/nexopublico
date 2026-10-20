package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.core.port.FilaSobDemandaPorta;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Lote da fila: cada pedido conclui ou falha sozinho, sem derrubar os demais. */
class ProcessarFilaSobDemandaUsecaseTest {

    private final List<String> eventos = new ArrayList<>();

    private final FilaSobDemandaPorta fila = new FilaSobDemandaPorta() {
        @Override public Solicitacao solicitar(String recurso, String idExterno, int maximoPendentes, boolean podeEnfileirar) { throw new UnsupportedOperationException(); }
        @Override public List<Pedido> reservar(int limite) {
            eventos.add("reservar " + limite);
            return List.of(new Pedido(1, "proposicao", "10", 1), new Pedido(2, "proposicao", "666", 1),
                    new Pedido(3, "votacao", "abc", 1), new Pedido(4, "proposicao", "20", 1));
        }
        @Override public void concluir(long pedidoId, int cargaId) { eventos.add("concluir " + pedidoId + " carga " + cargaId); }
        @Override public void falhar(long pedidoId, String erro) { eventos.add("falhar " + pedidoId); }
        @Override public int apagarResolvidos(int dias) { throw new UnsupportedOperationException(); }
    };

    /** Carga simulada: devolve 100 + id como id da carga; a proposição 666 não existe na Câmara. */
    private final CarregarProposicaoSobDemandaUsecase carga = new CarregarProposicaoSobDemandaUsecase(null, null, null) {
        @Override public Integer executar(Integer id) {
            if (id == 666) throw new IllegalStateException("404 da Câmara");
            return 100 + id;
        }
    };

    @Test
    void falhaDeUmPedidoNaoInterrompeOLote() {
        int concluidos = new ProcessarFilaSobDemandaUsecase(fila, carga).executar(5);

        assertThat(concluidos).isEqualTo(2);
        assertThat(eventos).containsExactly(
                "reservar 5",
                "concluir 1 carga 110",
                "falhar 2",
                "falhar 3",
                "concluir 4 carga 120");
    }
}
