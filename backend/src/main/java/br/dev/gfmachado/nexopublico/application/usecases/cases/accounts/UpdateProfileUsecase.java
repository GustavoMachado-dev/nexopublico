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

/**
 * Troca o perfil da conta (nome, nascimento, UF, perfil de uso), com as mesmas regras do cadastro. Uma conta sem o
 * aceite da versão vigente dos termos só salva o perfil junto com o aceite.
 */
@Component
public class UpdateProfileUsecase implements Usecase<UpdateProfileUsecase.Input, Void> {

    /** @param hoje Data de hoje em Brasília, para a idade. */
    public record Input(long userId, String nome, LocalDate nascimento, String uf, String perfil, boolean aceite, LocalDate hoje) {}

    private final UserPort users;

    public UpdateProfileUsecase(UserPort users) {
        this.users = users;
    }

    @Override
    public Void execute(Input p) {
        User u = users.byId(p.userId()).orElseThrow(InvalidCredentialsException::new).usuario();
        UserProfile perfil = ProfilePolicy.validate(p.nome(), p.nascimento(), p.uf(), p.perfil(), p.hoje());
        boolean inEffect = PrivacyPolicy.currentAcceptance(u.aceiteVersao());
        if (!inEffect && !p.aceite()) throw new InvalidDataException("aceite", "Aceite os Termos de uso e a Política de privacidade para continuar.");
        users.updateProfile(p.userId(), perfil);
        if (!inEffect) users.registerAcceptance(p.userId(), PrivacyPolicy.VERSION);
        return null;
    }
}
