package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.UserProfile;
import br.dev.gfmachado.nexopublico.core.model.User;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Contas de usuário (conta.usuario). */
public interface UserPort {

    /** Usuário e o hash da senha, para conferir a entrada. */
    record WithPassword(User user, String passwordHash) {}

    Optional<WithPassword> byEmail(String emailKey);

    Optional<WithPassword> byId(long id);

    /** Cria a conta; vazio se o e-mail já tem conta (corrida entre dois cadastros). */
    Optional<Long> create(String email, String passwordHash, UserProfile profile, String acceptanceVersion, OffsetDateTime acceptedAt);

    void updateProfile(long id, UserProfile profile);

    /** Registra o aceite da versão {@code version} dos termos, agora. */
    void registerAcceptance(long id, String version);

    /**
     * Contas com perfil, por grupo: {@code uf}, {@code faixa} (faixa etária em {@code hoje}: 18-24, 25-34, 35-44,
     * 45-59, 60+) ou {@code perfil}.
     */
    java.util.Map<String, Long> countBy(String grouping, java.time.LocalDate today);

    /** Como {@link #countBy(String, java.time.LocalDate)}, só entre as contas que usam a funcionalidade. */
    java.util.Map<String, Long> countBy(String grouping, java.time.LocalDate today, br.dev.gfmachado.nexopublico.core.model.AccountFeatureUsage action);

    void recordSignIn(long id);

    void changePassword(long id, String passwordHash);

    /** Troca o e-mail; false se o novo já tem conta. */
    boolean changeEmail(long id, String email);

    /** Apaga a conta e, em cascata, sessões, códigos e tentativas. */
    void remove(long id);

    /** Contas sem entrada desde {@code limite} e ainda sem aviso de inatividade. */
    List<User> unnotifiedAndInactiveSince(OffsetDateTime limit);

    void markInactivityNotice(long id);

    /** Apaga as contas avisadas antes de {@code noticeBefore} que não entraram depois do aviso; devolve quantas. */
    int deleteInactiveNotifiedBefore(OffsetDateTime noticeBefore);
}
