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

/** Followed items and their news on the site (docs/spec-contas-ia-infra.md, C2); there are no alert e-mails. */
@Service
@Transactional(timeout = 10)
public class AlertsService {

    private final FollowUsecase follow;
    private final UnfollowUsecase unfollow;
    private final ListFollowsUsecase list;
    private final SetAlertFrequencyUsecase frequency;
    private final UnsubscribeUsecase unsubscribe;
    private final SendAlertsUsecase send;

    public AlertsService(FollowUsecase follow, UnfollowUsecase unfollow, ListFollowsUsecase list,
                          SetAlertFrequencyUsecase frequency, UnsubscribeUsecase unsubscribe, SendAlertsUsecase send) {
        this.follow = follow;
        this.unfollow = unfollow;
        this.list = list;
        this.frequency = frequency;
        this.unsubscribe = unsubscribe;
        this.send = send;
    }

    /** Starts following an item. */
    public void follow(FollowUsecase.Input p) {
        follow.execute(p);
    }

    /** Stops following an item. */
    public void unfollow(UnfollowUsecase.Input p) {
        unfollow.execute(p);
    }

    /** Items the account follows, each with its recent news up to {@code today}, read-only. */
    @Transactional(readOnly = true, timeout = 10)
    public ListFollowsUsecase.Following follows(long userId) { return list.execute(userId); }

    public void setFrequency(SetAlertFrequencyUsecase.Input p) { frequency.execute(p); }

    public void unsubscribe(UnsubscribeUsecase.Input p) { unsubscribe.execute(p); }

    /** No transaction: each send is final, and each account's markers are written right after it. */
    @Transactional(propagation = Propagation.NEVER)
    public SendAlertsUsecase.Summary send(LocalDate today) { return send.execute(today); }
}
