package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Query models for legislative bodies (committees etc.) and the event agenda. */
public final class LegislativeBodyQueries {

    private LegislativeBodyQueries() {}

    /** @param kind Chamber code of the legislative body type. */
    public record Filter(String search, Integer kind, boolean activeOnly, int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    public record Listing(int id, String acronym, String name, String kind, String situation, int currentMembers) {}

    public record Member(int deputyId, String name, String party, String stateCode, String role, LocalDate start) {}

    public record StalledProposal(int id, String title, String synopsis, LocalDateTime since, long days) {}

    /**
     * @param averageAttendance Recorded attendances ÷ expected attendances (members on the date) at the meetings
     *                      held in the year; null when there are no meetings.
     */
    public record Detail(int id, String acronym, String name, String nickname, String kind, String situation,
                          String house, String room, int year, List<Member> members, int heldMeetings,
                          int canceledMeetings, Double averageAttendance, int waitingProposals,
                          List<StalledProposal> mostStalled) {}

    /** @param body Acronym of the legislative body. */
    public record LegislativeEventFilter(LocalDate start, LocalDate end, String body, String kind, String situation,
                                int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    public record LegislativeEvent(int id, LocalDateTime start, LocalDateTime end, String kind, String situation,
                         String description, String local, List<String> bodies, String agendaUrl) {}
}
