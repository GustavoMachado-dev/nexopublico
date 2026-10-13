package br.dev.gfmachado.nexopublico.core.model.consulta;

import br.dev.gfmachado.nexopublico.core.model.GastoCategoria;

import java.util.List;

/** Modelos de consulta do panorama de gastos e de fornecedores. Valores em centavos. */
public final class GastosConsulta {

    private GastosConsulta() {}

    /** @param partido Sigla do partido na data da despesa. */
    public record Filtro(int ano, Integer mes, String partido, String uf, Integer categoria) {}

    public record ValorMes(int mes, long total) {}

    public record GastoDeputado(int id, String nome, String partido, String uf, long total, int lancamentos) {}

    public record GastoPartido(String sigla, long total, int deputados) {}

    public record Panorama(long total, long lancamentos, int deputados, List<ValorMes> serieMensal,
                           List<GastoCategoria> porCategoria, List<GastoDeputado> maioresDeputados,
                           List<GastoPartido> porPartido) {}

    public record FiltroFornecedores(int ano, String busca, Integer categoria, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    /** @param id Id interno (fornecedor não tem id na Câmara; o CNPJ/CPF é a identificação pública). */
    public record Fornecedor(int id, String nome, String cnpjCpf, long total, int lancamentos, int deputados) {}

    public record FornecedorDetalhe(int id, String nome, String cnpjCpf, int ano, long total, int lancamentos,
                                    List<GastoDeputado> porDeputado, List<ValorMes> serieMensal,
                                    List<GastoCategoria> porCategoria) {}
}
