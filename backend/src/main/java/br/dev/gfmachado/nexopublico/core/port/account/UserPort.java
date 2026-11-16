package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.UserProfile;
import br.dev.gfmachado.nexopublico.core.model.User;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** User accounts ({@code conta.usuario}). */
public interface UserPort {

    /** User and password hash, to verify a sign-in. */
    record WithPassword(User user, String passwordHash) {}

    Optional<WithPassword> byEmail(String emailKey);

    Optional<WithPassword> byId(long id);

    /** Creates the account; empty if the email already has an account (race between two registrations). */
    Optional<Long> create(String email, String passwordHash, UserProfile profile, String acceptanceVersion, OffsetDateTime acceptedAt);

    void updateProfile(long id, UserProfile profile);

    /** Records acceptance of version {@code version} of the terms, now. */
    void registerAcceptance(long id, String version);

    /**
     * Accounts with a profile, per group: {@code uf}, {@code faixa} (age bracket at {@code today}: 18-24, 25-34,
     * 35-44, 45-59, 60+) or {@code perfil}.
     */
    java.util.Map<String, Long> countBy(String grouping, java.time.LocalDate today);

    /** Like {@link #countBy(String, java.time.LocalDate)}, but only among accounts that use the feature. */
    java.util.Map<String, Long> countBy(String grouping, java.time.LocalDate today, br.dev.gfmachado.nexopublico.core.model.AccountFeatureUsage action);

    void recordSignIn(long id);

    void changePassword(long id, String passwordHash);

    /** Changes the email; false if the new one already has an account. */
    boolean changeEmail(long id, String email);

    /** Deletes the account and, by cascade, its sessions, codes and attempts. */
    void remove(long id);

    /** Accounts with no sign-in since {@code limit} and not yet sent an inactivity notice. */
    List<User> unnotifiedAndInactiveSince(OffsetDateTime limit);

    void markInactivityNotice(long id);

    /** Deletes accounts notified before {@code noticeBefore} with no sign-in since the notice; returns how many. */
    int deleteInactiveNotifiedBefore(OffsetDateTime noticeBefore);
}
