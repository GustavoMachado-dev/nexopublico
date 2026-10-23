package br.dev.gfmachado.nexopublico.core.model.consulta;

import br.dev.gfmachado.nexopublico.core.model.GastoCategoria;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Modelos de consulta do panorama de gastos e de fornecedores. Valores em centavos. */
public final class GastosConsulta {

    private GastosConsulta() {}

    /** @param partido Sigla do partido na data da despesa. */
    public record Filtro(int ano, Integer mes, String partido, String uf, Integer categoria) {}

    public record ValorMes(int mes, long total) {}

    public record GastoDeputado(int id, String nome, String partido, String uf, long total, int lancamentos) {}

    public record GastoPartido(String sigla, long total, int deputados) {}

    public record GastoUf(String uf, long total, int deputados) {}

    /**
     * @param maioresDeputados Os primeiros de porDeputado.
     * @param porDeputado      Todos os deputados com gasto no filtro, do maior para o menor.
     */
    public record Panorama(long total, long lancamentos, int deputados, List<ValorMes> serieMensal,
                           List<GastoCategoria> porCategoria, List<GastoDeputado> maioresDeputados,
                           List<GastoPartido> porPartido, List<GastoDeputado> porDeputado, List<GastoUf> porUf) {}

    /**
     * Lançamentos acima do limite da própria categoria (laboratório de outliers).
     *
     * @param limites  Por categoria: limite e mediana, em centavos. Categorias fora do mapa não são avaliadas.
     * @param ordem    "razao" (valor ÷ limite, padrão), "valor" ou "data".
     */
    public record FiltroIncomuns(int ano, Map<Integer, long[]> limites, Integer categoria, String ordem, int pagina,
                                 int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    /** @param limite Limite da categoria no critério escolhido; {@code mediana}, a mediana dela (centavos). */
    public record LancamentoIncomum(int deputadoId, String deputado, String partido, String uf, int categoriaId,
                                    String categoria, Integer fornecedorId, String fornecedor, String cnpjCpf,
                                    LocalDate data, String numDocumento, long valor, long limite, long mediana,
                                    String urlDocumento) {}

    public record FiltroFornecedores(int ano, String busca, Integer categoria, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    /** @param id Id interno (fornecedor não tem id na Câmara; o CNPJ/CPF é a identificação pública). */
    public record Fornecedor(int id, String nome, String cnpjCpf, long total, int lancamentos, int deputados) {}

    public record FornecedorDetalhe(int id, String nome, String cnpjCpf, int ano, long total, int lancamentos,
                                    List<GastoDeputado> porDeputado, List<ValorMes> serieMensal,
                                    List<GastoCategoria> porCategoria) {}
}
