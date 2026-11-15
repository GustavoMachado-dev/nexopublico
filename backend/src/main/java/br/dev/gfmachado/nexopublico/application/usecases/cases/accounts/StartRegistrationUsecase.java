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
     * @param chaveIp IPv4 ou /64 de quem pediu (IpAddress); null se desconhecido.
     * @param hoje    Data de hoje em Brasília, para a idade.
     */
    public record Input(String email, String senha, String nome, LocalDate nascimento, String uf, String perfil, boolean aceite,
                         String chaveIp, LocalDate hoje) {}

    private final UserPort usuarios;
    private final PendingRegistrationPort pendentes;
    private final NewPassword senhaNova;
    private final AccountLimits limites;
    private final AccountMail correio;
    private final AccountParameters parametros;

    public StartRegistrationUsecase(UserPort usuarios, PendingRegistrationPort pendentes, NewPassword senhaNova,
                                  AccountLimits limites, AccountMail correio, AccountParameters parametros) {
        this.usuarios = usuarios;
        this.pendentes = pendentes;
        this.senhaNova = senhaNova;
        this.limites = limites;
        this.correio = correio;
        this.parametros = parametros;
    }

    @Override
    public Void executar(Input p) {
        String email = NormalizedEmail.de(p.email())
                .orElseThrow(() -> new InvalidDataException("email", "Informe um e-mail válido."));
        String chave = NormalizedEmail.chave(email);
        UserProfile perfil = ProfilePolicy.validar(p.nome(), p.nascimento(), p.uf(), p.perfil(), p.hoje());
        if (!p.aceite()) throw new InvalidDataException("aceite", "Aceite os Termos de uso e a Política de privacidade para continuar.");
        String senhaHash = senhaNova.validarEGerarHash(p.senha());
        limites.envioDeCodigo(chave, p.chaveIp());

        if (usuarios.porEmail(chave).isPresent()) {
            var m = AccountMessages.cadastroJaExiste(parametros.siteUrl());
            correio.aviso("AVISO_CADASTRO_EXISTENTE", null, email, m);
            return null;
        }
        limites.cadastro(p.chaveIp());
        String codigo = VerificationCode.gerar();
        pendentes.salvar(chave, email, senhaHash, perfil, PrivacyPolicy.VERSAO,
                VerificationCode.hash(parametros.segredoCodigos(), VerificationPurpose.CADASTRO, chave, codigo),
                OffsetDateTime.now(ZoneOffset.UTC).plus(AccountCodes.VALIDADE));
        var m = AccountMessages.codigoCadastro(codigo);
        correio.codigo("CODIGO_CADASTRO", null, email, m);
        return null;
    }
}
