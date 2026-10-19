package br.dev.gfmachado.nexopublico.application.usecases.cases.analises;

import br.dev.gfmachado.nexopublico.application.service.ConsultasPesadas;
import br.dev.gfmachado.nexopublico.core.port.DespesaPorta;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Valores líquidos de todos os lançamentos do ano, por categoria: a leitura cara do laboratório de outliers.
 * Em cache por ano, para que cada combinação de critério e categoria não releia o ano inteiro do banco.
 *
 * Só o laboratório usa este cache. A carga das despesas lê direto da porta, para não calcular as estatísticas
 * com os valores de antes da carga.
 */
@Component
public class ValoresPorCategoria {

    private final DespesaPorta despesas;
    private final ConsultasPesadas pesadas;

    public ValoresPorCategoria(DespesaPorta despesas, ConsultasPesadas pesadas) {
        this.despesas = despesas;
        this.pesadas = pesadas;
    }

    @Cacheable(value = "valores-categoria", sync = true)
    public Map<Integer, long[]> doAno(int ano) {
        return pesadas.executar(() -> despesas.valoresPorCategoria(ano));
    }
}
