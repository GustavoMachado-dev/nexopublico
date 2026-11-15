package br.dev.gfmachado.nexopublico.application.usecases.cases.visits;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.VisitPort;
import br.dev.gfmachado.nexopublico.core.rule.AutomatedAccess;
import br.dev.gfmachado.nexopublico.core.rule.VisitOrigin;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Registra uma página vista e, se for a primeira do navegador no dia, uma visita. Acessos automatizados não
 * contam. O IP e o User-Agent só entram no hash e não são guardados.
 *
 * Teto: cada IP (IPv6 por /64) soma no máximo {@link DailySalt#MAX_BROWSERS_PER_IP} visitas por dia.
 * Sem ele, um laço trocando o User-Agent somaria uma visita a cada requisição. Acima do teto, a página ainda
 * conta como página vista. Limitação: vários visitantes atrás do mesmo IP (rede de empresa, universidade,
 * CGNAT de operadora) acima do teto não são contados como visitas.
 *
 * Origin: a visita nova soma uma visita à origem do Referer da página (ver VisitOrigin), no tipo da página
 * ('pagina' ou 'incorporado'). Como a visita é contada uma vez por dia, a origem e o tipo são os da primeira
 * página do dia daquele navegador.
 */
@Component
public class RecordVisitUsecase implements Usecase<RecordVisitUsecase.Input, RecordVisitUsecase.Situation> {

    /**
     * @param day     Dia no horário de Brasília.
     * @param referer Cabeçalho Referer da página, só quando aponta para outro site; null se não houver.
     * @param kind    'pagina' ou 'incorporado'; null vale 'pagina'.
     */
    public record Input(LocalDate day, String ip, String userAgent, String referer, String kind) {}

    /** Origens distintas por dia e tipo; acima disso, a visita conta em "outras" (ver V7). */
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
