package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.SetAlertFrequencyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.UnfollowUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.UnsubscribeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.SendAlertsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.ListFollowsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.FollowUsecase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Alertas por e-mail (docs/spec-contas-ia-infra.md, C2). */
@Service
@Transactional(timeout = 10)
public class AlertsService {

    private final FollowUsecase seguir;
    private final UnfollowUsecase deixarDeSeguir;
    private final ListFollowsUsecase listar;
    private final SetAlertFrequencyUsecase frequencia;
    private final UnsubscribeUsecase descadastrar;
    private final SendAlertsUsecase enviar;

    public AlertsService(FollowUsecase seguir, UnfollowUsecase deixarDeSeguir, ListFollowsUsecase listar,
                          SetAlertFrequencyUsecase frequencia, UnsubscribeUsecase descadastrar, SendAlertsUsecase enviar) {
        this.seguir = seguir;
        this.deixarDeSeguir = deixarDeSeguir;
        this.listar = listar;
        this.frequencia = frequencia;
        this.descadastrar = descadastrar;
        this.enviar = enviar;
    }

    public void seguir(FollowUsecase.Input p) { seguir.executar(p); }

    public void deixarDeSeguir(UnfollowUsecase.Input p) { deixarDeSeguir.executar(p); }

    @Transactional(readOnly = true, timeout = 10)
    public ListFollowsUsecase.Following seguimentos(long usuarioId) { return listar.executar(usuarioId); }

    public void definirFrequencia(SetAlertFrequencyUsecase.Input p) { frequencia.executar(p); }

    public void descadastrar(UnsubscribeUsecase.Input p) { descadastrar.executar(p); }

    /** Sem transação: cada envio é definitivo, e as marcas de cada conta são gravadas logo depois dele. */
    @Transactional(propagation = Propagation.NEVER)
    public SendAlertsUsecase.Summary enviar(LocalDate hoje) { return enviar.executar(hoje); }
}
