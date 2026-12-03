package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.UserProfile;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.ProfilePolicy;
import br.dev.gfmachado.nexopublico.core.rule.PrivacyPolicy;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/*
 * Updates the profile using the same validation rules as registration.
 * Requires explicit acceptance when the account lacks acceptance for the
 * current version of the terms.
 */
@Component
public class UpdateProfileUsecase implements Usecase<UpdateProfileUsecase.Input, Void> {

    /* Carries the profile fields and the Brasília date used to validate age. */
    public record Input(
        long userId,
        String name,
        LocalDate birth,
        String stateCode,
        String profile,
        boolean acceptance,
        LocalDate today
    ) {}

    private final UserPort users;

    /* Uses the account port for profile and acceptance updates. */
    public UpdateProfileUsecase(UserPort users) {
        this.users = users;
    }

    /* Validates the profile and any required acceptance before making updates. */
    @Override
    public Void execute(Input p) {
        long userId = p.userId();
        
        User u = (users.byId(userId)
            .orElseThrow(InvalidCredentialsException::new)
            .user()
        );

        UserProfile profile = ProfilePolicy.validate(
            p.name(),
            p.birth(),
            p.stateCode(),
            p.profile(),
            p.today()
        );

        boolean inEffect = PrivacyPolicy.currentAcceptance(u.acceptanceVersion());
        
        if (!inEffect && !p.acceptance()) {
            throw new InvalidDataException(
                "aceite",
                "Aceite os Termos de uso e a Política de privacidade para continuar."
            );
        }

        users.updateProfile(userId, profile);
        
        if (!inEffect) {
            users.registerAcceptance(userId, PrivacyPolicy.VERSION);
        }
        return null;
    }
}