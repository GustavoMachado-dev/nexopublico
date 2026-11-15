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
 * Primeiro passo do cadastro: valida o e-mail, a senha e o perfil (ProfilePolicy), guarda o cadastro pendente e envia o código. Se o e-mail
 * já tem conta, envia um aviso a ele em vez do código; a resposta é a mesma nos dois casos, para não revelar quem
 * tem conta. A conta só existe depois de ConfirmRegistrationUsecase.
 */
@Component
public class StartRegistrationUsecase implements Usecase<StartRegistrationUsecase.Input, Void> {

    /**
     * @param ipKey IPv4 ou /64 de quem pediu (IpAddress); null se desconhecido.
     * @param hoje    Data de hoje em Brasília, para a idade.
     */
    public record Input(String email, String senha, String nome, LocalDate nascimento, String uf, String perfil, boolean aceite,
                         String ipKey, LocalDate hoje) {}

    private final UserPort users;
    private final PendingRegistrationPort pendentes;
    private final NewPassword newPassword;
    private final AccountLimits limits;
    private final AccountMail mail;
    private final AccountParameters parameters;

    public StartRegistrationUsecase(UserPort users, PendingRegistrationPort pendentes, NewPassword newPassword,
                                  AccountLimits limits, AccountMail mail, AccountParameters parameters) {
        this.users = users;
        this.pendentes = pendentes;
        this.newPassword = newPassword;
        this.limits = limits;
        this.mail = mail;
        this.parameters = parameters;
    }

    @Override
    public Void execute(Input p) {
        String email = NormalizedEmail.from(p.email())
                .orElseThrow(() -> new InvalidDataException("email", "Informe um e-mail válido."));
        String chave = NormalizedEmail.chave(email);
        UserProfile perfil = ProfilePolicy.validate(p.nome(), p.nascimento(), p.uf(), p.perfil(), p.hoje());
        if (!p.aceite()) throw new InvalidDataException("aceite", "Aceite os Termos de uso e a Política de privacidade para continuar.");
        String passwordHash = newPassword.validateAndHash(p.senha());
        limits.codeSending(chave, p.ipKey());

        if (users.byEmail(chave).isPresent()) {
            var m = AccountMessages.registrationAlreadyExists(parameters.siteUrl());
            mail.aviso("AVISO_CADASTRO_EXISTENTE", null, email, m);
            return null;
        }
        limits.registration(p.ipKey());
        String codigo = VerificationCode.generate();
        pendentes.save(chave, email, passwordHash, perfil, PrivacyPolicy.VERSION,
                VerificationCode.hash(parameters.segredoCodigos(), VerificationPurpose.CADASTRO, chave, codigo),
                OffsetDateTime.now(ZoneOffset.UTC).plus(AccountCodes.VALIDITY));
        var m = AccountMessages.registrationCode(codigo);
        mail.codigo("CODIGO_CADASTRO", null, email, m);
        return null;
    }
}
