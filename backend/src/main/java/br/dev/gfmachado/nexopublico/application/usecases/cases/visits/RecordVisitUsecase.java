package br.dev.gfmachado.nexopublico.application.usecases.cases.visits;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.VisitPort;
import br.dev.gfmachado.nexopublico.core.rule.AutomatedAccess;
import br.dev.gfmachado.nexopublico.core.rule.VisitOrigin;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Records a page view and, if it is the browser's first of the day, a visit. Automated accesses do not
 * count. The IP and the User-Agent only go into the hash and are not stored.
 *
 * Cap: each IP (IPv6 by /64) adds at most {@link DailySalt#MAX_BROWSERS_PER_IP} visits per day.
 * Without it, a loop changing the User-Agent would add a visit on every request. Above the cap, the page still
 * counts as a page view. Limitation: several visitors behind the same IP (company network, university,
 * carrier CGNAT) above the cap are not counted as visits.
 *
 * Origin: a new visit adds one visit to the origin of the page's Referer (see VisitOrigin), under the page kind
 * ('pagina' or 'incorporado'). Since the visit is counted once a day, the origin and kind are those of that
 * browser's first page of the day.
 */
@Component
public class RecordVisitUsecase implements Usecase<RecordVisitUsecase.Input, RecordVisitUsecase.Situation> {

    /**
     * @param day     Day in Brasília time.
     * @param referer The page's Referer header, only when it points to another site; null if there is none.
     * @param kind    'pagina' or 'incorporado'; null means 'pagina'.
     */
    public record Input(LocalDate day, String ip, String userAgent, String referer, String kind) {}

    /** Distinct origins per day and kind; above this, the visit counts under "outras" (see V7). */
    static final int ORIGINS_CAP_PER_DAY = 500;

    public enum Situation { VISITA_NOVA, PAGINA_VISTA, IGNORADA_AUTOMATIZADA }

    private final DailySalt salt;
    private final VisitPort visits;

    public RecordVisitUsecase(DailySalt salt, VisitPort visits) {
        this.salt = salt;
        this.visits = visits;
    }

    @Override
    public Situation execute(Input input) {
        if (AutomatedAccess.is(input.userAgent())) return Situation.IGNORADA_AUTOMATIZADA;
        DailySalt.Result id = salt.identify(input.day(), input.ip() == null ? "" : input.ip(), input.userAgent());
        if (id.newSalt()) visits.deleteHashesBefore(input.day());
        boolean created = visits.register(input.day(), id.hash(), salt.belowCap(id.ipKey()));
        if (!created) return Situation.PAGINA_VISTA;
        salt.countBrowser(id.ipKey());
        String kind = "incorporado".equals(input.kind()) ? "incorporado" : "pagina";
        visits.recordOrigin(input.day(), kind, VisitOrigin.from(input.referer()), ORIGINS_CAP_PER_DAY);
        return Situation.VISITA_NOVA;
    }
}
