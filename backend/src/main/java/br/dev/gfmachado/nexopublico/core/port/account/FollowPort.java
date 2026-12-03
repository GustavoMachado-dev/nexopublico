package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.model.FollowTargetType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Items followed by accounts ({@code conta.seguimento}). */
public interface FollowPort {

    /** Whether the target exists in the database (deputy, proposal or topic by Chamber id; Plenary always). */
    boolean targetExists(FollowTargetType kind, String target);

    /**
     * Starts following, with the marks at the current maximum (only what appears afterwards becomes an alert),
     * while the account follows fewer than {@code limit} items. Following the same item again changes nothing.
     * The account's row stays locked from the check to the insert, so concurrent requests cannot go past the
     * limit.
     *
     * @return false when the item is new and the account already follows {@code limit} items
     */
    boolean follow(long userId, FollowTargetType kind, String target, int limit);

    void unfollow(long userId, FollowTargetType kind, String target);

    int count(long userId);

    /** Followed items, with the display name, newest first. */
    List<Follow> list(long userId);

    Optional<Follow> find(long userId, FollowTargetType kind, String target);
}
