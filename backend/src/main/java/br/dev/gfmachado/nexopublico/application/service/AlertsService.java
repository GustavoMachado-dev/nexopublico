package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.SetAlertFrequencyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.UnfollowUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.UnsubscribeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.SendAlertsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.ListFollowsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.FollowUsecase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Alertas por e-mail (docs/spec-contas-ia-infra.md, C2). */
@Service
@Transactional(timeout = 10)
public class AlertsService {

    private final FollowUsecase follow;
    private final UnfollowUsecase unfollow;
    private final ListFollowsUsecase list;
    private final SetAlertFrequencyUsecase frequencia;
    private final UnsubscribeUsecase unsubscribe;
    private final SendAlertsUsecase send;

    public AlertsService(FollowUsecase follow, UnfollowUsecase unfollow, ListFollowsUsecase list,
                          SetAlertFrequencyUsecase frequencia, UnsubscribeUsecase unsubscribe, SendAlertsUsecase send) {
        this.follow = follow;
        this.unfollow = unfollow;
        this.list = list;
        this.frequencia = frequencia;
        this.unsubscribe = unsubscribe;
        this.send = send;
    }

    public void follow(FollowUsecase.Input p) { follow.execute(p); }

    public void unfollow(UnfollowUsecase.Input p) { unfollow.execute(p); }

    @Transactional(readOnly = true, timeout = 10)
    public ListFollowsUsecase.Following follows(long userId) { return list.execute(userId); }

    public void setFrequency(SetAlertFrequencyUsecase.Input p) { frequencia.execute(p); }

    public void unsubscribe(UnsubscribeUsecase.Input p) { unsubscribe.execute(p); }

    /** Sem transação: cada envio é definitivo, e as marcas de cada conta são gravadas logo depois dele. */
    @Transactional(propagation = Propagation.NEVER)
    public SendAlertsUsecase.Summary send(LocalDate hoje) { return send.execute(hoje); }
}
