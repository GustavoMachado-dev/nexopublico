package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;
import java.util.List;

/** Modelos de consulta de partidos numa legislatura. */
public final class PartyQueries {

    private PartyQueries() {}

    /**
     * @param caucus             Deputies em exercício cujo registro mais recente é no partido.
     * @param averageCohesion         Média do índice de Rice nas votações nominais do Plenário (0 a 1).
     * @param comparedVotingEvents  Votações em que partido e Governo orientaram Sim ou Não.
     * @param alignedWithGovernment    Dessas, em quantas a orientação foi igual.
     * @param totalSpending          Gasto da cota dos deputados enquanto no partido (centavos).
     * @param deputiesWithSpending   Deputies com gasto pelo partido na legislatura.
     */
    public record Listing(int id, String acronym, String name, int caucus, Double averageCohesion,
                           int comparedVotingEvents, int alignedWithGovernment, long totalSpending, int deputiesWithSpending) {}

    public record Member(int deputyId, String name, String stateCode, String situation) {}

    public record Migration(int deputyId, String name, String otherParty, LocalDate date) {}

    public record CaucusMonth(LocalDate month, int deputies) {}

    public record Detail(Listing summary, Integer electoralNumber, String logoUrl, int term,
                          List<Member> members, List<Migration> arrivals, List<Migration> departures,
                          List<CaucusMonth> caucusOverTime) {}
}
