package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Modelos de consulta de órgãos (comissões etc.) e da agenda de eventos. */
public final class LegislativeBodyQueries {

    private LegislativeBodyQueries() {}

    /** @param kind Código do tipo de órgão na Câmara. */
    public record Filter(String search, Integer kind, boolean activeOnly, int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    public record Listing(int id, String acronym, String name, String kind, String situation, int currentMembers) {}

    public record Member(int deputyId, String name, String party, String stateCode, String role, LocalDate start) {}

    public record StalledProposal(int id, String title, String synopsis, LocalDateTime since, long days) {}

    /**
     * @param averageAttendance Presenças registradas ÷ presenças esperadas (membros na data) nas reuniões
     *                      realizadas do ano; null sem reuniões.
     */
    public record Detail(int id, String acronym, String name, String nickname, String kind, String situation,
                          String house, String room, int year, List<Member> members, int heldMeetings,
                          int canceledMeetings, Double averageAttendance, int waitingProposals,
                          List<StalledProposal> mostStalled) {}

    /** @param body Sigla do órgão. */
    public record LegislativeEventFilter(LocalDate start, LocalDate end, String body, String kind, String situation,
                                int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    public record LegislativeEvent(int id, LocalDateTime start, LocalDateTime end, String kind, String situation,
                         String description, String local, List<String> bodies, String agendaUrl) {}
}
