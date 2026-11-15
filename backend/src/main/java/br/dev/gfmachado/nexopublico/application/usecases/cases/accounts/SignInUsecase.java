package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.exception.LimitExceededException;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordHashPort;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordAttemptPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * SignIn com e-mail e senha, sem código (decisão D-4). Proteções no lugar do segundo fator: até
 * {@value #POR_CONTA} senhas erradas por conta e {@value #POR_IP} por IP em {@link #JANELA} (429 acima disso),
 * mesma mensagem para conta inexistente e senha errada, e o mesmo custo de hash nos dois casos (o tempo de
 * resposta não revela se o e-mail tem conta).
 */
@Component
public class SignInUsecase implements Usecase<SignInUsecase.Input, AccountSessions.OpenSession> {

    static final int POR_CONTA = 10;
    static final int POR_IP = 30;
    static final Duration JANELA = Duration.ofMinutes(15);

    public record Input(String email, String senha, String chaveIp, String userAgent) {}

    private final UserPort usuarios;
    private final PasswordHashPort hash;
    private final PasswordAttemptPort tentativas;
    private final AccountSessions sessoes;
    private volatile String hashFicticio;

    public SignInUsecase(UserPort usuarios, PasswordHashPort hash, PasswordAttemptPort tentativas, AccountSessions sessoes) {
        this.usuarios = usuarios;
        this.hash = hash;
        this.tentativas = tentativas;
        this.sessoes = sessoes;
    }

    @Override
    public AccountSessions.OpenSession executar(Input p) {
        String ip = p.chaveIp() == null ? "desconhecido" : p.chaveIp();
        OffsetDateTime desde = OffsetDateTime.now(ZoneOffset.UTC).minus(JANELA);
        if (tentativas.doIpDesde(ip, desde) >= POR_IP) throw limite();

        Optional<UserPort.WithPassword> conta = NormalizedEmail.de(p.email()).map(NormalizedEmail::chave).flatMap(usuarios::porEmail);
        if (conta.isPresent() && tentativas.doUsuarioDesde(conta.get().usuario().id(), desde) >= POR_CONTA) throw limite();

        String senha = p.senha() == null ? "" : p.senha();
        boolean confere = conta.isPresent() ? hash.confere(senha, conta.get().senhaHash()) : confereFicticio(senha);
        if (!confere) {
            tentativas.registrar(conta.map(c -> c.usuario().id()).orElse(null), ip);
            throw new InvalidCredentialsException();
        }
        long id = conta.get().usuario().id();
        usuarios.registrarEntrada(id);
        tentativas.limparDoUsuario(id);
        return sessoes.abrir(conta.get().usuario(), p.userAgent());
    }

    /** Mesmo custo de uma conferência real, para conta inexistente; o resultado é sempre falso. */
    private boolean confereFicticio(String senha) {
        if (hashFicticio == null) hashFicticio = hash.gerar("senha-ficticia-para-igualar-o-tempo");
        hash.confere(senha, hashFicticio);
        return false;
    }

    private static LimitExceededException limite() {
        return new LimitExceededException("Muitas tentativas. Tente novamente mais tarde ou recupere a senha.", 900);
    }
}
