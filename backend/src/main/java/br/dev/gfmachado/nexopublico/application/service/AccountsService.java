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

import java.util.List;
import java.util.Optional;

/**
 * User accounts (docs/spec-contas-ia-infra.md, C1). Each operation runs in a transaction; a wrong code or password
 * does not roll the transaction back (noRollbackFor), so that the counted attempt stays recorded.
 */
@Service
@Transactional(timeout = 10, noRollbackFor = {InvalidCodeException.class, InvalidCredentialsException.class})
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

    public AccountsService(StartRegistrationUsecase startRegistration, ConfirmRegistrationUsecase confirmRegistration,
                         SignInUsecase signIn, ValidateSessionUsecase validateSession, SignOutUsecase signOut,
                         ListSessionsUsecase listSessions, EndSessionUsecase endSession,
                         StartPasswordRecoveryUsecase startRecovery, ConfirmPasswordRecoveryUsecase confirmRecovery,
                         StartEmailChangeUsecase startEmailChange, ConfirmEmailChangeUsecase confirmEmailChange,
                         StartAccountDeletionUsecase startDeletion, ConfirmAccountDeletionUsecase confirmDeletion,
                         ExportAccountDataUsecase export, CleanUpAccountsUsecase clear, UpdateProfileUsecase updateProfile,
                         QueryPublicUsageUsecase publicUsage) {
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

    public void startRegistration(StartRegistrationUsecase.Input p) { startRegistration.execute(p); }

    public AccountSessions.OpenSession confirmRegistration(ConfirmRegistrationUsecase.Input p) { return confirmRegistration.execute(p); }

    public AccountSessions.OpenSession signIn(SignInUsecase.Input p) { return signIn.execute(p); }

    public Optional<User> sessionUser(String token) { return validateSession.execute(token); }

    /** The session's user, or 401: for operations by a signed-in user. */
    public User requireSession(String token) {
        return validateSession.execute(token).orElseThrow(() -> new InvalidCredentialsException("Sessão inválida ou expirada."));
    }

    public void updateProfile(UpdateProfileUsecase.Input p) { updateProfile.execute(p); }

    public void signOut(SignOutUsecase.Input p) { signOut.execute(p); }

    public List<ListSessionsUsecase.Session> sessions(ListSessionsUsecase.Input p) { return listSessions.execute(p); }

    public void endSession(EndSessionUsecase.Input p) { endSession.execute(p); }

    public void startRecovery(StartPasswordRecoveryUsecase.Input p) { startRecovery.execute(p); }

    public void confirmRecovery(ConfirmPasswordRecoveryUsecase.Input p) { confirmRecovery.execute(p); }

    public void startEmailChange(StartEmailChangeUsecase.Input p) { startEmailChange.execute(p); }

    public void confirmEmailChange(ConfirmEmailChangeUsecase.Input p) { confirmEmailChange.execute(p); }

    public void startDeletion(StartAccountDeletionUsecase.Input p) { startDeletion.execute(p); }

    public void confirmDeletion(ConfirmAccountDeletionUsecase.Input p) { confirmDeletion.execute(p); }

    @Transactional(readOnly = true, timeout = 10)
    public ExportAccountDataUsecase.Data export(long userId) { return export.execute(userId); }

    @Transactional(readOnly = true, timeout = 5)
    public QueryPublicUsageUsecase.PublicStats publicUsage(java.time.LocalDate today) { return publicUsage.execute(today); }

    @Transactional(timeout = 120)
    public CleanUpAccountsUsecase.Summary clear() { return clear.execute(null); }
}
