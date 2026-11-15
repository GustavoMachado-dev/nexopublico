package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

/**
 * Sessões abertas do usuário, para a página da conta. Cada uma é identificada pelos 12 primeiros caracteres do
 * hash do token (não pelo token), o que basta para encerrá-la e não permite usá-la.
 */
@Component
public class ListSessionsUsecase implements Usecase<ListSessionsUsecase.Input, List<ListSessionsUsecase.Session>> {

    public record Input(long usuarioId, String tokenAtual) {}

    public record Session(String id, String descricao, OffsetDateTime criadaEm, OffsetDateTime expiraEm, boolean atual) {}

    static final int TAMANHO_ID = 12;

    private final SessionPort sessoes;

    public ListSessionsUsecase(SessionPort sessoes) {
        this.sessoes = sessoes;
    }

    @Override
    public List<Session> executar(Input p) {
        byte[] atual = p.tokenAtual() == null ? new byte[0] : VerificationCode.hashToken(p.tokenAtual());
        return sessoes.doUsuario(p.usuarioId(), OffsetDateTime.now(ZoneOffset.UTC)).stream()
                .map(s -> new Session(HexFormat.of().formatHex(s.tokenHash()).substring(0, TAMANHO_ID), s.descricao(),
                        s.criadaEm(), s.expiraEm(), Arrays.equals(s.tokenHash(), atual)))
                .toList();
    }
}
