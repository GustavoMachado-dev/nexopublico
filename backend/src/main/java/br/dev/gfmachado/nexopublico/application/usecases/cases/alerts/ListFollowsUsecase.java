package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import br.dev.gfmachado.nexopublico.core.port.account.NewsPort;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Lists what the account follows, each item with its recent news, shown on the site (there are no alert
 * e-mails).
 */
@Component
public class ListFollowsUsecase implements Usecase<ListFollowsUsecase.Input, ListFollowsUsecase.Following> {

    /** Days back from today in which a fact counts as news. */
    static final int WINDOW_DAYS = 30;

    /** News shown per item, the most recent first. */
    static final int PER_ITEM = 10;

    /** Carries the account and today's date in Brasília, the end of the news window. */
    public record Input(
        long userId,
        LocalDate today
    ) {}

    /** A followed item and its news in the window, the most recent first. */
    public record Item(
        Follow follow,
        List<NewsPort.NewsItem> news
    ) {}

    /** Holds the followed items, newest first, and the maximum number of items allowed per account. */
    public record Following(
        List<Item> items,
        int max
    ) {}

    private final FollowPort follows;
    private final NewsPort news;

    /** Uses the follow port to read the followed items and the news port to read their news. */
    public ListFollowsUsecase(FollowPort follows, NewsPort news) {
        this.follows = follows;
        this.news = news;
    }

    /** Reads the account's followed items and the news of each one, with the cap from FollowUsecase. */
    @Override
    public Following execute(Input input) {
        LocalDate since = input.today().minusDays(WINDOW_DAYS);

        List<Item> items = (follows.list(input.userId())
            .stream()
            .map(
                s -> new Item(
                    s,
                    news.find(withoutMarks(s), since, PER_ITEM).news()
                )
            )
            .toList()
        );

        return new Following(items, FollowUsecase.MAX);
    }

    /**
     * The followed item with its marks at zero: the marks were the e-mail's "already notified", and on the site
     * every fact in the window is news.
     */
    private static Follow withoutMarks(Follow s) {
        return new Follow(
            s.userId(),
            s.kind(),
            s.target(),
            s.name(),
            s.createdOn(),
            0,
            0,
            0,
            s.sex()
        );
    }
}
