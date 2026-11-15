package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;
import java.util.List;

/** Modelos de consulta de partidos numa legislatura. */
public final class PartyQueries {

    private PartyQueries() {}

    /**
     * @param bancada             Deputies em exercício cujo registro mais recente é no partido.
     * @param coesaoMedia         Média do índice de Rice nas votações nominais do Plenário (0 a 1).
     * @param comparedVotingEvents  Votações em que partido e Governo orientaram Sim ou Não.
     * @param alignedWithGovernment    Dessas, em quantas a orientação foi igual.
     * @param gastoTotal          Gasto da cota dos deputados enquanto no partido (centavos).
     * @param deputiesWithSpending   Deputies com gasto pelo partido na legislatura.
     */
    public record Listing(int id, String sigla, String nome, int bancada, Double coesaoMedia,
                           int comparedVotingEvents, int alignedWithGovernment, long gastoTotal, int deputiesWithSpending) {}

    public record Member(int deputadoId, String nome, String uf, String situacao) {}

    public record Migration(int deputadoId, String nome, String outroPartido, LocalDate data) {}

    public record CaucusMonth(LocalDate mes, int deputados) {}

    public record Detail(Listing resumo, Integer numeroEleitoral, String urlLogo, int legislatura,
                          List<Member> membros, List<Migration> entradas, List<Migration> saidas,
                          List<CaucusMonth> bancadaNoTempo) {}
}
