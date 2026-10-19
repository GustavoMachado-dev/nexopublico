package br.dev.gfmachado.nexopublico.application.usecases.cases.visitas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.VisitaPorta;
import br.dev.gfmachado.nexopublico.core.rule.AcessoAutomatizado;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Registra uma página vista e, se for a primeira do navegador no dia, uma visita. Acessos automatizados não
 * contam. O IP e o User-Agent só entram no hash e não são guardados.
 *
 * Teto: cada IP (IPv6 por /64) soma no máximo {@link SalDiario#MAXIMO_NAVEGADORES_POR_IP} visitas por dia.
 * Sem ele, um laço trocando o User-Agent somaria uma visita a cada requisição. Acima do teto, a página ainda
 * conta como página vista. Limitação: vários visitantes atrás do mesmo IP (rede de empresa, universidade,
 * CGNAT de operadora) acima do teto não são contados como visitas.
 */
@Component
public class RegistrarVisitaUsecase implements Usecase<RegistrarVisitaUsecase.Pedido, RegistrarVisitaUsecase.Situacao> {

    /** @param dia Dia no horário de Brasília. */
    public record Pedido(LocalDate dia, String ip, String userAgent) {}

    public enum Situacao { VISITA_NOVA, PAGINA_VISTA, IGNORADA_AUTOMATIZADA }

    private final SalDiario sal;
    private final VisitaPorta visitas;

    public RegistrarVisitaUsecase(SalDiario sal, VisitaPorta visitas) {
        this.sal = sal;
        this.visitas = visitas;
    }

    @Override
    public Situacao executar(Pedido pedido) {
        if (AcessoAutomatizado.eh(pedido.userAgent())) return Situacao.IGNORADA_AUTOMATIZADA;
        SalDiario.Resultado id = sal.identificar(pedido.dia(), pedido.ip() == null ? "" : pedido.ip(), pedido.userAgent());
        if (id.salNovo()) visitas.apagarHashesAntesDe(pedido.dia());
        boolean nova = visitas.registrar(pedido.dia(), id.hash(), sal.abaixoDoTeto(id.chaveIp()));
        if (!nova) return Situacao.PAGINA_VISTA;
        sal.contarNavegador(id.chaveIp());
        return Situacao.VISITA_NOVA;
    }
}
