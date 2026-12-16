package br.dev.gfmachado.nexopublico.application.usecases.cases.visits;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.VisitPort;
import br.dev.gfmachado.nexopublico.core.rule.AutomatedAccess;
import br.dev.gfmachado.nexopublico.core.rule.VisitOrigin;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Identifies the browser of the day and, if it is its first page of the day, records a visit and its origin.
 * Automated accesses do not count. The IP and the User-Agent only go into the hash and are not stored. The
 * page views and visits themselves are counted in memory by VisitCounter (see VisitsService) and written in
 * batch.
 *
 * Cap: each IP (IPv6 by /64) adds at most {@link DailySalt#MAX_BROWSERS_PER_IP} visits per day.
 * Without it, a loop changing the User-Agent would add a visit on every request. Above the cap,
 * the page still counts as a page view. Limitation: several visitors behind the same IP
 * (company network, university, carrier CGNAT) above the cap are not counted as visits.
 *
 * Origin: a new visit adds one visit to the origin of the page's Referer (see VisitOrigin),
 * under the page kind ('pagina' or 'incorporado'). Since the visit is counted once a day, the
 * origin and kind are those of that browser's first page of the day.
 */
@Component
public class RecordVisitUsecase implements Usecase<RecordVisitUsecase.Input, RecordVisitUsecase.Situation> {

    /**
     * Carries the request's IP and User-Agent, which only go into the hash.
     *
     * @param day day in Brasília time
     * @param referer the page's Referer header, only when it points to another site; null if there is none
     * @param kind 'pagina' or 'incorporado'; null means 'pagina'
     */
    public record Input(
        LocalDate day,
        String ip,
        String userAgent,
        String referer,
        String kind
    ) {}

    /** Distinct origins per day and kind; above this, the visit counts under "outras" (see V7). */
    static final int ORIGINS_CAP_PER_DAY = 500;

    /** Outcome of a request. */
    public enum Situation {

        /** First page of the browser on the day: a visit and a page view. */
        NEW_VISIT,

        /** Page view of a browser already counted on the day, or of an IP above the cap. */
        PAGE_VIEW,

        /** Automated access, not counted. */
        IGNORED_AUTOMATED
    }

    private final DailySalt salt;
    private final VisitPort visits;

    /** Receives the daily salt and the visit store. */
    public RecordVisitUsecase(DailySalt salt, VisitPort visits) {
        this.salt = salt;
        this.visits = visits;
    }

    /**
     * Ignores automated accesses before identifying the browser. A new salt deletes the hashes of
     * the previous days.
     */
    @Override
    public Situation execute(Input input) {
        if (AutomatedAccess.is(input.userAgent())) {
            return Situation.IGNORED_AUTOMATED;
        }

        DailySalt.Result id = salt.identify(
            input.day(),
            input.ip() == null ? "" : input.ip(),
            input.userAgent()
        );

        if (id.newSalt()) {
            visits.deleteHashesBefore(input.day());
        }

        boolean created = salt.belowCap(id.ipKey()) && visits.newBrowser(input.day(), id.hash());

        if (!created) {
            return Situation.PAGE_VIEW;
        }

        salt.countBrowser(id.ipKey());
        String kind = "incorporado".equals(input.kind()) ? "incorporado" : "pagina";

        visits.recordOrigin(
            input.day(),
            kind,
            VisitOrigin.from(input.referer()),
            ORIGINS_CAP_PER_DAY
        );

        return Situation.NEW_VISIT;
    }
}
