package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.SessaoUsuario;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.port.conta.SessaoPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import br.dev.gfmachado.nexopublico.core.rule.CodigoVerificacao;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * Usuário de uma sessão, se ela existe e não expirou. A validade é renovada pelo uso, no máximo uma vez por dia
 * (para não gravar a cada página).
 */
@Component
public class ValidarSessaoUsecase implements Usecase<String, Optional<Usuario>> {

    private final SessaoPorta sessoes;
    private final UsuarioPorta usuarios;

    public ValidarSessaoUsecase(SessaoPorta sessoes, UsuarioPorta usuarios) {
        this.sessoes = sessoes;
        this.usuarios = usuarios;
    }

    @Override
    public Optional<Usuario> executar(String token) {
        if (token == null || token.isBlank() || token.length() > 100) return Optional.empty();
        byte[] hash = CodigoVerificacao.hashToken(token);
        OffsetDateTime agora = OffsetDateTime.now(ZoneOffset.UTC);
        Optional<SessaoUsuario> sessao = sessoes.buscar(hash).filter(s -> s.expiraEm().isAfter(agora));
        if (sessao.isEmpty()) return Optional.empty();
        OffsetDateTime novaValidade = agora.plus(SessoesConta.VALIDADE);
        if (Duration.between(sessao.get().expiraEm(), novaValidade).compareTo(Duration.ofDays(1)) > 0) {
            sessoes.renovar(hash, novaValidade);
        }
        return usuarios.porId(sessao.get().usuarioId()).map(UsuarioPorta.ComSenha::usuario);
    }
}
