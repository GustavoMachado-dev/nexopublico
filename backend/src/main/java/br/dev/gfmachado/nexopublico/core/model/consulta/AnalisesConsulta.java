package br.dev.gfmachado.nexopublico.core.model.consulta;

import java.util.List;

/** Modelos das análises: proximidade de voto, sobreposição de frentes e gargalos de tramitação. */
public final class AnalisesConsulta {

    private AnalisesConsulta() {}

    /** Voto Sim (1) ou Não (2) de um deputado numa votação nominal do Plenário; demais opções não entram. */
    public record VotoBinario(int deputadoId, int votacaoId, boolean sim) {}

    /** Partido e UF mais recentes do deputado na legislatura. */
    public record DeputadoInfo(int id, String nome, String partido, String uf) {}

    public record Ponto(int id, String nome, String partido, String uf, double x, double y, int votacoes) {}

    /**
     * @param varianciaExplicada Fração da variação das distâncias representada pelos 2 eixos (0 a 1).
     */
    public record MapaProximidade(int legislatura, int votacoes, int deputados, double varianciaExplicada,
                                  List<Ponto> pontos) {}

    /** @param concordancia Fração das votações em comum (ambos votaram Sim ou Não) com o mesmo voto. */
    public record Semelhanca(int id, String nome, String partido, String uf, double concordancia,
                             int votacoesEmComum) {}

    public record MembrosFrente(int frenteId, String titulo, int[] deputados) {}

    public record Sobreposicao(Refs.FrenteRef a, Refs.FrenteRef b, double jaccard, int emComum) {}

    /**
     * @param passagens   Quantas vezes uma proposição passou pelo órgão no ano (com saída registrada).
     * @param paradasAgora Proposições que estão no órgão agora.
     */
    public record Gargalo(int orgaoId, String sigla, String nome, int passagens, double medianaDias, double p90Dias,
                          int paradasAgora) {}
}
