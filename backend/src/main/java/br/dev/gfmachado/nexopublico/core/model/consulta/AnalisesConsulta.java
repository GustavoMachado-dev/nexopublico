package br.dev.gfmachado.nexopublico.core.model.consulta;

import br.dev.gfmachado.nexopublico.core.rule.DeteccaoOutliers;

import java.util.List;

/** Modelos das análises: proximidade de voto, sobreposição de frentes e gargalos de tramitação. */
public final class AnalisesConsulta {

    private AnalisesConsulta() {}

    /** Voto Sim (1) ou Não (2) de um deputado numa votação nominal do Plenário; demais opções não entram. */
    public record VotoBinario(int deputadoId, int votacaoId, boolean sim) {}

    /** Partido e UF mais recentes do deputado na legislatura. */
    public record DeputadoInfo(int id, String nome, String partido, String uf) {}

    /** @param grupos Grupo do deputado em cada agrupamento, na ordem de {@link MapaProximidade#agrupamentos()}. */
    public record Ponto(int id, String nome, String partido, String uf, double x, double y, int votacoes,
                        int[] grupos) {}

    /**
     * @param varianciaExplicada Fração da variação das distâncias representada pelos 2 eixos (0 a 1).
     * @param varianciaX         Parte dela representada pelo eixo x; {@code varianciaY}, pelo eixo y.
     * @param silhuetas          Silhueta média de cada k testado, para justificar a escolha do número de grupos.
     * @param kSugerido          O k com maior silhueta entre os agrupamentos devolvidos.
     */
    public record MapaProximidade(int legislatura, int votacoes, int deputados, double varianciaExplicada,
                                  double varianciaX, double varianciaY, List<Ponto> pontos,
                                  List<Agrupamento> agrupamentos, List<Silhueta> silhuetas, int kSugerido,
                                  List<ConcordanciaPartido> partidos) {}

    public record Agrupamento(int k, double silhueta, List<Grupo> grupos) {}

    /**
     * @param concordancia Concordância média entre os membros deste grupo e os de cada grupo, na ordem dos
     *                     grupos (a posição do próprio grupo é a concordância interna).
     */
    public record Grupo(int indice, int deputados, int medoideId, String medoideNome, double[] concordancia) {}

    public record Silhueta(int k, double valor) {}

    /** @param concordanciaInterna Concordância média entre pares de deputados do partido que estão no mapa. */
    public record ConcordanciaPartido(String partido, int deputados, double concordanciaInterna) {}

    /**
     * Laboratório de outliers das despesas da cota: cada categoria é o grupo de comparação dos próprios lançamentos.
     *
     * @param avaliados  Lançamentos positivos nas categorias com amostra suficiente.
     * @param histograma Só quando uma categoria é escolhida; vazio nos demais casos.
     */
    public record LaboratorioOutliers(int ano, DeteccaoOutliers.Criterio criterio, Integer categoria, int lancamentos,
                                      int avaliados, int acima, long valorAcima, List<CategoriaOutliers> categorias,
                                      List<DeteccaoOutliers.Faixa> histograma) {}

    public record CategoriaOutliers(int id, String nome, DeteccaoOutliers.Resumo resumo) {}

    /** @param concordancia Fração das votações em comum (ambos votaram Sim ou Não) com o mesmo voto. */
    public record Semelhanca(int id, String nome, String partido, String uf, double concordancia,
                             int votacoesEmComum) {}

    public record MembrosFrente(int frenteId, String titulo, int[] deputados) {}

    /** @param membrosA Tamanho da frente a; {@code membrosB}, da frente b. */
    public record Sobreposicao(Refs.FrenteRef a, Refs.FrenteRef b, double jaccard, int emComum, int membrosA,
                               int membrosB) {}

    /**
     * @param passagens   Quantas vezes uma proposição passou pelo órgão no ano (com saída registrada).
     * @param paradasAgora Proposições que estão no órgão agora.
     */
    public record Gargalo(int orgaoId, String sigla, String nome, int passagens, double medianaDias, double p90Dias,
                          int paradasAgora) {}
}
