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

/*
 * Validates a registration request and prepares it for confirmation.
 * For a new address, saves a pending registration and attempts to send its code.
 * For an existing account, attempts to send a notice. Both paths return null
 * on completion. ConfirmRegistrationUsecase creates the account.
 */
@Component
public class StartRegistrationUsecase implements Usecase<StartRegistrationUsecase.Input, Void> {

    /*
     * The IP key represents an IPv4 address or an IPv6 /64 prefix from IpAddress.
     * It is null when unknown. The Brasília date is used to validate age.
     */
    public record Input(
        String email,
        String password,
        String name,
        LocalDate birth,
        String stateCode,
        String profile,
        boolean acceptance,
        String ipKey,
        LocalDate today
    ) {}

    private final UserPort users;
    private final PendingRegistrationPort pendingCount;
    private final NewPassword newPassword;
    private final AccountLimits limits;
    private final AccountMail mail;
    private final AccountParameters parameters;

    /* Receives the account stores, password validator, limit checks and email service. */
    public StartRegistrationUsecase(
        UserPort users,
        PendingRegistrationPort pendingCount,
        NewPassword newPassword,
        AccountLimits limits,
        AccountMail mail,
        AccountParameters parameters
    ) {
        this.users = users;
        this.pendingCount = pendingCount;
        this.newPassword = newPassword;
        this.limits = limits;
        this.mail = mail;
        this.parameters = parameters;
    }

    /*
     * Applies the password validation limit before the breach lookup and the
     * hash, and the code request limit before looking up the email address.
     */
    @Override
    public Void execute(Input p) {
        String email = (NormalizedEmail.from(p.email())
            .orElseThrow(
                () -> new InvalidDataException(
                    "email",
                    "Informe um e-mail válido."
                )
            )
        );
        
        String key = NormalizedEmail.key(email);
        UserProfile profile = ProfilePolicy.validate(
            p.name(),
            p.birth(),
            p.stateCode(),
            p.profile(),
            p.today()
        );

        if (!p.acceptance()) {
            throw new InvalidDataException(
                "aceite",
                "Aceite os Termos de uso e a Política de privacidade para continuar."
            );
        }

        limits.passwordCheck(p.ipKey());
        String passwordHash = newPassword.validateAndHash(p.password());
        limits.codeSending(key, p.ipKey());

        if (users.byEmail(key).isPresent()) {
            var m = AccountMessages.registrationAlreadyExists(parameters.siteUrl());
            mail.warning(
                "AVISO_CADASTRO_EXISTENTE",
                null,
                email,
                m
            );
            return null;
        }

        limits.registration(p.ipKey());
        
        String code = VerificationCode.generate();
        var codeHash = VerificationCode.hash(
            parameters.codesSecret(),
            VerificationPurpose.CADASTRO,
            key,
            code
        );
        
        OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC).plus(AccountCodes.VALIDITY);

        pendingCount.save(
            key,
            email,
            passwordHash,
            profile,
            PrivacyPolicy.VERSION,
            codeHash,
            expiresAt
        );

        var m = AccountMessages.registrationCode(code);
        mail.registrationCode(
            "CODIGO_CADASTRO",
            email,
            m
        );

        return null;
    }
}