package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.AlertFrequency;
import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.model.FollowTargetType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Items followed by accounts ({@code conta.seguimento}). */
public interface FollowPort {

    /** Account that receives alerts: id, email and the last check. */
    record Recipient(long userId, String email, AlertFrequency frequency, OffsetDateTime checkedAt) {}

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
    void follow(long userId, FollowTargetType kind, String target);

    void unfollow(long userId, FollowTargetType kind, String target);

    int count(long userId);

    /** Followed items, with the display name, newest first. */
    List<Follow> list(long userId);

    Optional<Follow> find(long userId, FollowTargetType kind, String target);

    AlertFrequency frequency(long userId);

    void setFrequency(long userId, AlertFrequency frequency);

    /** Accounts with a frequency other than {@code NONE} and at least one followed item. */
    List<Recipient> recipients();

    /** Advances the item's marks up to what was sent. */
    void advance(long userId, FollowTargetType kind, String target, int votingMark, int proposalMark, int proceedingMark);

    void markVerification(long userId);
}
