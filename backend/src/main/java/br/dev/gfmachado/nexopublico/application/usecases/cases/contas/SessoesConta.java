package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.port.conta.SessaoPorta;
import br.dev.gfmachado.nexopublico.core.rule.CodigoVerificacao;
import br.dev.gfmachado.nexopublico.core.rule.DescricaoNavegador;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Abertura de sessão: token aleatório devolvido uma vez a quem entrou; no banco, só o SHA-256 dele. Validade de
 * {@link #VALIDADE}, renovada pelo uso (ValidarSessaoUsecase).
 */
@Component
public class SessoesConta {

    public static final Duration VALIDADE = Duration.ofDays(30);

    /** @param token Só existe aqui e no cookie de quem entrou. */
    public record SessaoAberta(String token, OffsetDateTime expiraEm, Usuario usuario) {}

    private final SessaoPorta sessoes;

    public SessoesConta(SessaoPorta sessoes) {
        this.sessoes = sessoes;
    }

    SessaoAberta abrir(Usuario usuario, String userAgent) {
        String token = CodigoVerificacao.token();
        OffsetDateTime expira = OffsetDateTime.now(ZoneOffset.UTC).plus(VALIDADE);
        sessoes.criar(CodigoVerificacao.hashToken(token), usuario.id(), expira, DescricaoNavegador.de(userAgent));
        return new SessaoAberta(token, expira, usuario);
    }
}
