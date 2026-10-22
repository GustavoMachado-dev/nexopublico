package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.conta.SessaoPorta;
import br.dev.gfmachado.nexopublico.core.rule.CodigoVerificacao;
import org.springframework.stereotype.Component;

/** Encerra a sessão do token ou, com {@code todas}, todas as sessões do mesmo usuário. */
@Component
public class SairUsecase implements Usecase<SairUsecase.Pedido, Void> {

    public record Pedido(String token, boolean todas) {}

    private final SessaoPorta sessoes;

    public SairUsecase(SessaoPorta sessoes) {
        this.sessoes = sessoes;
    }

    @Override
    public Void executar(Pedido p) {
        if (p.token() == null) return null;
        byte[] hash = CodigoVerificacao.hashToken(p.token());
        if (p.todas()) sessoes.buscar(hash).ifPresent(s -> sessoes.encerrarTodas(s.usuarioId()));
        else sessoes.encerrar(hash);
        return null;
    }
}
