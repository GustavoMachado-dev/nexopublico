package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.UnfollowUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.ListFollowsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.FollowUsecase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Followed items and their news on the site (docs/spec-contas-ia-infra.md, C2); there are no alert e-mails. */
@Service
@Transactional(timeout = 10)
public class AlertsService {

    private final FollowUsecase follow;
    private final UnfollowUsecase unfollow;
    private final ListFollowsUsecase list;

    /** Receives the follow use cases. */
    public AlertsService(FollowUsecase follow, UnfollowUsecase unfollow, ListFollowsUsecase list) {
        this.follow = follow;
        this.unfollow = unfollow;
        this.list = list;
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
    public ListFollowsUsecase.Following follows(long userId, LocalDate today) {
        return list.execute(new ListFollowsUsecase.Input(userId, today));
    }
}
