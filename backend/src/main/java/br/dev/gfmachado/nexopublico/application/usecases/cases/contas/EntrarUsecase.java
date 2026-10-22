package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.CredenciaisInvalidasException;
import br.dev.gfmachado.nexopublico.core.exception.LimiteExcedidoException;
import br.dev.gfmachado.nexopublico.core.port.conta.HashSenhaPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.TentativaSenhaPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import br.dev.gfmachado.nexopublico.core.rule.EmailNormalizado;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * Entrada com e-mail e senha, sem código (decisão D-4). Proteções no lugar do segundo fator: até
 * {@value #POR_CONTA} senhas erradas por conta e {@value #POR_IP} por IP em {@link #JANELA} (429 acima disso),
 * mesma mensagem para conta inexistente e senha errada, e o mesmo custo de hash nos dois casos (o tempo de
 * resposta não revela se o e-mail tem conta).
 */
@Component
public class EntrarUsecase implements Usecase<EntrarUsecase.Pedido, SessoesConta.SessaoAberta> {

    static final int POR_CONTA = 10;
    static final int POR_IP = 30;
    static final Duration JANELA = Duration.ofMinutes(15);

    public record Pedido(String email, String senha, String chaveIp, String userAgent) {}

    private final UsuarioPorta usuarios;
    private final HashSenhaPorta hash;
    private final TentativaSenhaPorta tentativas;
    private final SessoesConta sessoes;
    private volatile String hashFicticio;

    public EntrarUsecase(UsuarioPorta usuarios, HashSenhaPorta hash, TentativaSenhaPorta tentativas, SessoesConta sessoes) {
        this.usuarios = usuarios;
        this.hash = hash;
        this.tentativas = tentativas;
        this.sessoes = sessoes;
    }

    @Override
    public SessoesConta.SessaoAberta executar(Pedido p) {
        String ip = p.chaveIp() == null ? "desconhecido" : p.chaveIp();
        OffsetDateTime desde = OffsetDateTime.now(ZoneOffset.UTC).minus(JANELA);
        if (tentativas.doIpDesde(ip, desde) >= POR_IP) throw limite();

        Optional<UsuarioPorta.ComSenha> conta = EmailNormalizado.de(p.email()).map(EmailNormalizado::chave).flatMap(usuarios::porEmail);
        if (conta.isPresent() && tentativas.doUsuarioDesde(conta.get().usuario().id(), desde) >= POR_CONTA) throw limite();

        String senha = p.senha() == null ? "" : p.senha();
        boolean confere = conta.isPresent() ? hash.confere(senha, conta.get().senhaHash()) : confereFicticio(senha);
        if (!confere) {
            tentativas.registrar(conta.map(c -> c.usuario().id()).orElse(null), ip);
            throw new CredenciaisInvalidasException();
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

    private static LimiteExcedidoException limite() {
        return new LimiteExcedidoException("Muitas tentativas de entrada. Espere 15 minutos ou recupere a senha.", 900);
    }
}
