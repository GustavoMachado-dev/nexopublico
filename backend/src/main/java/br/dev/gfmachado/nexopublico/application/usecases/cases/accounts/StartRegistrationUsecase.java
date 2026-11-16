package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.model.UserProfile;
import br.dev.gfmachado.nexopublico.core.port.account.PendingRegistrationPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import br.dev.gfmachado.nexopublico.core.rule.ProfilePolicy;
import br.dev.gfmachado.nexopublico.core.rule.PrivacyPolicy;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * First registration step: validates the e-mail, the password and the profile (ProfilePolicy), stores the pending
 * registration and sends the code. If the e-mail already has an account, sends it a notice instead of the code; the
 * response is the same in both cases, so as not to reveal who has an account. The account only exists after
 * ConfirmRegistrationUsecase.
 */
@Component
public class StartRegistrationUsecase implements Usecase<StartRegistrationUsecase.Input, Void> {

    /**
     * @param ipKey IPv4 or /64 of the requester (IpAddress); null if unknown.
     * @param today Today's date in Brasília, for the age.
     */
    public record Input(String email, String password, String name, LocalDate birth, String stateCode, String profile, boolean acceptance,
                         String ipKey, LocalDate today) {}

    private final UserPort users;
    private final PendingRegistrationPort pendingCount;
    private final NewPassword newPassword;
    private final AccountLimits limits;
    private final AccountMail mail;
    private final AccountParameters parameters;

    public StartRegistrationUsecase(UserPort users, PendingRegistrationPort pendingCount, NewPassword newPassword,
                                  AccountLimits limits, AccountMail mail, AccountParameters parameters) {
        this.users = users;
        this.pendingCount = pendingCount;
        this.newPassword = newPassword;
        this.limits = limits;
        this.mail = mail;
        this.parameters = parameters;
    }

    @Override
    public Void execute(Input p) {
        String email = NormalizedEmail.from(p.email())
                .orElseThrow(() -> new InvalidDataException("email", "Informe um e-mail válido."));
        String key = NormalizedEmail.key(email);
        UserProfile profile = ProfilePolicy.validate(p.name(), p.birth(), p.stateCode(), p.profile(), p.today());
        if (!p.acceptance()) throw new InvalidDataException("aceite", "Aceite os Termos de uso e a Política de privacidade para continuar.");
        String passwordHash = newPassword.validateAndHash(p.password());
        limits.codeSending(key, p.ipKey());

        if (users.byEmail(key).isPresent()) {
            var m = AccountMessages.registrationAlreadyExists(parameters.siteUrl());
            mail.warning("AVISO_CADASTRO_EXISTENTE", null, email, m);
            return null;
        }
        limits.registration(p.ipKey());
        String code = VerificationCode.generate();
        pendingCount.save(key, email, passwordHash, profile, PrivacyPolicy.VERSION,
                VerificationCode.hash(parameters.codesSecret(), VerificationPurpose.CADASTRO, key, code),
                OffsetDateTime.now(ZoneOffset.UTC).plus(AccountCodes.VALIDITY));
        var m = AccountMessages.registrationCode(code);
        mail.code("CODIGO_CADASTRO", null, email, m);
        return null;
    }
}
