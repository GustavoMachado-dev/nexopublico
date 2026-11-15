package br.dev.gfmachado.nexopublico.application.usecases.cases.visitas;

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
 * Teto: cada IP (IPv6 por /64) soma no máximo {@link DailySalt#MAXIMO_NAVEGADORES_POR_IP} visitas por dia.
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
     * @param dia     Dia no horário de Brasília.
     * @param referer Cabeçalho Referer da página, só quando aponta para outro site; null se não houver.
     * @param tipo    'pagina' ou 'incorporado'; null vale 'pagina'.
     */
    public record Input(LocalDate dia, String ip, String userAgent, String referer, String tipo) {}

    /** Origens distintas por dia e tipo; acima disso, a visita conta em "outras" (ver V7). */
    static final int TETO_ORIGENS_POR_DIA = 500;

    public enum Situation { VISITA_NOVA, PAGINA_VISTA, IGNORADA_AUTOMATIZADA }

    private final DailySalt sal;
    private final VisitPort visitas;

    public RecordVisitUsecase(DailySalt sal, VisitPort visitas) {
        this.sal = sal;
        this.visitas = visitas;
    }

    @Override
    public Situation executar(Input pedido) {
        if (AutomatedAccess.eh(pedido.userAgent())) return Situation.IGNORADA_AUTOMATIZADA;
        DailySalt.Result id = sal.identificar(pedido.dia(), pedido.ip() == null ? "" : pedido.ip(), pedido.userAgent());
        if (id.salNovo()) visitas.apagarHashesAntesDe(pedido.dia());
        boolean nova = visitas.registrar(pedido.dia(), id.hash(), sal.abaixoDoTeto(id.chaveIp()));
        if (!nova) return Situation.PAGINA_VISTA;
        sal.contarNavegador(id.chaveIp());
        String tipo = "incorporado".equals(pedido.tipo()) ? "incorporado" : "pagina";
        visitas.registrarOrigem(pedido.dia(), tipo, VisitOrigin.de(pedido.referer()), TETO_ORIGENS_POR_DIA);
        return Situation.VISITA_NOVA;
    }
}
