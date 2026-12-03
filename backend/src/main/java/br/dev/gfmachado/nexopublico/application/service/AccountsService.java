package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.UpdateProfileUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmRegistrationUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.QueryPublicUsageUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmAccountDeletionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmPasswordRecoveryUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmEmailChangeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.EndSessionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.SignInUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ExportAccountDataUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartRegistrationUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartAccountDeletionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartPasswordRecoveryUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartEmailChangeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.CleanUpAccountsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ListSessionsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.SignOutUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.AccountSessions;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ValidateSessionUsecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * User accounts (docs/spec-contas-ia-infra.md, C1). Each operation runs in a transaction; a wrong
 * code or password does not roll the transaction back (noRollbackFor), so that the counted
 * attempt stays recorded.
 */
@Service
@Transactional(
    timeout = 10,
    noRollbackFor = {InvalidCodeException.class, InvalidCredentialsException.class}
)
public class AccountsService {

    private final StartRegistrationUsecase startRegistration;
    private final ConfirmRegistrationUsecase confirmRegistration;
    private final SignInUsecase signIn;
    private final ValidateSessionUsecase validateSession;
    private final SignOutUsecase signOut;
    private final ListSessionsUsecase listSessions;
    private final EndSessionUsecase endSession;
    private final StartPasswordRecoveryUsecase startRecovery;
    private final ConfirmPasswordRecoveryUsecase confirmRecovery;
    private final StartEmailChangeUsecase startEmailChange;
    private final ConfirmEmailChangeUsecase confirmEmailChange;
    private final StartAccountDeletionUsecase startDeletion;
    private final ConfirmAccountDeletionUsecase confirmDeletion;
    private final ExportAccountDataUsecase export;
    private final CleanUpAccountsUsecase clear;
    private final UpdateProfileUsecase updateProfile;
    private final QueryPublicUsageUsecase publicUsage;

    /** Receives the account use cases. */
    public AccountsService(
        StartRegistrationUsecase startRegistration,
        ConfirmRegistrationUsecase confirmRegistration,
        SignInUsecase signIn,
        ValidateSessionUsecase validateSession,
        SignOutUsecase signOut,
        ListSessionsUsecase listSessions,
        EndSessionUsecase endSession,
        StartPasswordRecoveryUsecase startRecovery,
        ConfirmPasswordRecoveryUsecase confirmRecovery,
        StartEmailChangeUsecase startEmailChange,
        ConfirmEmailChangeUsecase confirmEmailChange,
        StartAccountDeletionUsecase startDeletion,
        ConfirmAccountDeletionUsecase confirmDeletion,
        ExportAccountDataUsecase export,
        CleanUpAccountsUsecase clear,
        UpdateProfileUsecase updateProfile,
        QueryPublicUsageUsecase publicUsage
    ) {
        this.startRegistration = startRegistration;
        this.confirmRegistration = confirmRegistration;
        this.signIn = signIn;
        this.validateSession = validateSession;
        this.signOut = signOut;
        this.listSessions = listSessions;
        this.endSession = endSession;
        this.startRecovery = startRecovery;
        this.confirmRecovery = confirmRecovery;
        this.startEmailChange = startEmailChange;
        this.confirmEmailChange = confirmEmailChange;
        this.startDeletion = startDeletion;
        this.confirmDeletion = confirmDeletion;
        this.export = export;
        this.clear = clear;
        this.updateProfile = updateProfile;
        this.publicUsage = publicUsage;
    }

    /** Starts a registration; the code goes to the e-mail address. */
    public void startRegistration(StartRegistrationUsecase.Input p) {
        startRegistration.execute(p);
    }

    /** Confirms a registration with its code, creates the account and opens a session. */
    public AccountSessions.OpenSession confirmRegistration(ConfirmRegistrationUsecase.Input p) {
        return confirmRegistration.execute(p);
    }

    /** Signs in with e-mail and password and opens a session. */
    public AccountSessions.OpenSession signIn(SignInUsecase.Input p) {
        return signIn.execute(p);
    }

    /** User of an unexpired session; empty when the token matches none. */
    public Optional<User> sessionUser(String token) {
        return validateSession.execute(token);
    }

    /**
     * The session's user, or 401: for operations by a signed-in user.
     *
     * @throws InvalidCredentialsException (401) when the session is invalid or expired
     */
    public User requireSession(String token) {
        return (
            validateSession.execute(token)
            .orElseThrow(() -> new InvalidCredentialsException("Sessão inválida ou expirada."))
        );
    }

    /** Updates the profile of the account. */
    public void updateProfile(UpdateProfileUsecase.Input p) {
        updateProfile.execute(p);
    }

    /** Closes the current session. */
    public void signOut(SignOutUsecase.Input p) {
        signOut.execute(p);
    }

    /** Open sessions of the user, for the account page. */
    public List<ListSessionsUsecase.Session> sessions(ListSessionsUsecase.Input p) {
        return listSessions.execute(p);
    }

    /** Closes one of the user's sessions. */
    public void endSession(EndSessionUsecase.Input p) {
        endSession.execute(p);
    }

    /** Starts a password recovery; the code goes to the account's address. */
    public void startRecovery(StartPasswordRecoveryUsecase.Input p) {
        startRecovery.execute(p);
    }

    /** Sets a new password with the recovery code and closes all sessions. */
    public void confirmRecovery(ConfirmPasswordRecoveryUsecase.Input p) {
        confirmRecovery.execute(p);
    }

    /** Starts an e-mail change; the code goes to the new address. */
    public void startEmailChange(StartEmailChangeUsecase.Input p) {
        startEmailChange.execute(p);
    }

    /** Confirms an e-mail change with the code sent to the new address. */
    public void confirmEmailChange(ConfirmEmailChangeUsecase.Input p) {
        confirmEmailChange.execute(p);
    }

    /** Starts an account deletion; the code goes to the account's address. */
    public void startDeletion(StartAccountDeletionUsecase.Input p) {
        startDeletion.execute(p);
    }

    /** Deletes the account after checking the deletion code. */
    public void confirmDeletion(ConfirmAccountDeletionUsecase.Input p) {
        confirmDeletion.execute(p);
    }

    /** All the data of the account, read-only, for the user to download. */
    @Transactional(readOnly = true, timeout = 10)
    public ExportAccountDataUsecase.Data export(long userId) {
        return export.execute(userId);
    }

    /** Public statistics of audience and feature usage, read-only. */
    @Transactional(readOnly = true, timeout = 5)
    public QueryPublicUsageUsecase.PublicStats publicUsage(LocalDate today) {
        return publicUsage.execute(today);
    }

    /** Applies the account retention rules, with a longer timeout. */
    @Transactional(timeout = 120)
    public CleanUpAccountsUsecase.Summary clear() {
        return clear.execute(null);
    }
}
