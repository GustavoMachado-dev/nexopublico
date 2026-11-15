package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.PendingRegistrationPort;
import br.dev.gfmachado.nexopublico.core.port.account.CodePort;
import br.dev.gfmachado.nexopublico.core.port.account.EmailLogPort;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordAttemptPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;

/**
 * Retenção (docs/spec-contas-ia-infra.md, 2.6, decisão D-7): cadastros e códigos expirados há mais de 24 h,
 * sessões expiradas há mais de 7 dias, tentativas de senha com mais de 1 dia, registros de envio de e-mail com
 * mais de 90 dias; aviso às contas sem entrada há
 * {@link #INATIVIDADE} e exclusão das avisadas há {@link #PRAZO_APOS_AVISO} que não entraram depois do aviso.
 */
@Component
public class CleanUpAccountsUsecase implements Usecase<Void, CleanUpAccountsUsecase.Summary> {

    static final Period INATIVIDADE = Period.ofMonths(12);
    static final Duration PRAZO_APOS_AVISO = Duration.ofDays(30);

    public record Summary(int cadastros, int codigos, int sessoes, int tentativas, int envios, int avisadas, int excluidas) {}

    private final PendingRegistrationPort pendentes;
    private final CodePort codigos;
    private final SessionPort sessoes;
    private final PasswordAttemptPort tentativas;
    private final UserPort usuarios;
    private final EmailLogPort envios;
    private final AccountMail correio;
    private final AccountParameters parametros;

    public CleanUpAccountsUsecase(PendingRegistrationPort pendentes, CodePort codigos, SessionPort sessoes,
                               PasswordAttemptPort tentativas, UserPort usuarios, EmailLogPort envios,
                               AccountMail correio, AccountParameters parametros) {
        this.envios = envios;
        this.pendentes = pendentes;
        this.codigos = codigos;
        this.sessoes = sessoes;
        this.tentativas = tentativas;
        this.usuarios = usuarios;
        this.correio = correio;
        this.parametros = parametros;
    }

    @Override
    public Summary executar(Void entrada) {
        OffsetDateTime agora = OffsetDateTime.now(ZoneOffset.UTC);
        int cadastros = pendentes.apagarExpirados(agora.minusHours(24));
        int cods = codigos.apagarExpirados(agora.minusHours(24));
        int sess = sessoes.apagarExpiradas(agora.minusDays(7));
        int tent = tentativas.apagarAntesDe(agora.minusDays(1));
        int env = envios.apagarAntesDe(agora.minusDays(90));
        int avisadas = 0;
        for (User u : usuarios.semAvisoEInativasDesde(agora.minus(INATIVIDADE))) {
            var m = AccountMessages.avisoInatividade(parametros.siteUrl());
            // Só marca o aviso se o e-mail saiu: sem aviso, a conta não é excluída.
            if (correio.aviso("AVISO_INATIVIDADE", u.id(), u.email(), m)) {
                usuarios.marcarAvisoInatividade(u.id());
                avisadas++;
            }
        }
        int excluidas = usuarios.excluirInativasAvisadasAntesDe(agora.minus(PRAZO_APOS_AVISO));
        return new Summary(cadastros, cods, sess, tent, env, avisadas, excluidas);
    }
}
