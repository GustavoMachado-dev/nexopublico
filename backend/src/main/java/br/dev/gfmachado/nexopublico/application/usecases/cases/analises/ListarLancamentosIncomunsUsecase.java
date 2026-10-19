package br.dev.gfmachado.nexopublico.application.usecases.cases.analises;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.GastosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaGastosPorta;
import br.dev.gfmachado.nexopublico.core.rule.DeteccaoOutliers;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/** Lançamentos acima do limite da própria categoria, no critério escolhido, com paginação. */
@Component
public class ListarLancamentosIncomunsUsecase
        implements Usecase<ListarLancamentosIncomunsUsecase.Pedido, Pagina<GastosConsulta.LancamentoIncomum>> {

    public record Pedido(int ano, Integer categoria, DeteccaoOutliers.Criterio criterio, String ordem, int pagina,
                         int itens) {}

    private final AnalisarOutliersUsecase laboratorio;
    private final ConsultaGastosPorta gastos;

    public ListarLancamentosIncomunsUsecase(AnalisarOutliersUsecase laboratorio, ConsultaGastosPorta gastos) {
        this.laboratorio = laboratorio;
        this.gastos = gastos;
    }

    @Override
    public Pagina<GastosConsulta.LancamentoIncomum> executar(Pedido pedido) {
        // Os limites saem do laboratório do ano inteiro (em cache), não dependem da categoria filtrada.
        AnalisesConsulta.LaboratorioOutliers lab = laboratorio.executar(
                new AnalisarOutliersUsecase.Pedido(pedido.ano(), null, pedido.criterio()));
        Map<Integer, long[]> limites = new HashMap<>();
        for (AnalisesConsulta.CategoriaOutliers c : lab.categorias()) {
            if (c.resumo().limite() != null) limites.put(c.id(), new long[]{c.resumo().limite(), c.resumo().mediana()});
        }
        return gastos.lancamentosIncomuns(new GastosConsulta.FiltroIncomuns(pedido.ano(), limites, pedido.categoria(),
                pedido.ordem(), pedido.pagina(), pedido.itens()));
    }
}
