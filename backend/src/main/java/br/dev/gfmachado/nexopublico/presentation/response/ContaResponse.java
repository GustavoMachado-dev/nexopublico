package br.dev.gfmachado.nexopublico.presentation.response;

import java.time.OffsetDateTime;
import java.util.List;

/** Respostas das rotas internas de conta. */
public final class ContaResponse {

    private ContaResponse() {}

    public record Usuario(long id, String email, OffsetDateTime criadoEm) {}

    /** @param sessao Token da sessão: o site o guarda no cookie e não o mostra. */
    public record SessaoAberta(String sessao, OffsetDateTime expiraEm, Usuario usuario) {}

    /** @param id Início do hash do token: identifica a sessão sem permitir usá-la. */
    public record SessaoListada(String id, String descricao, OffsetDateTime criadaEm, OffsetDateTime expiraEm, boolean atual) {}

    /** @param exportadoEm Momento da exportação. */
    public record Dados(OffsetDateTime exportadoEm, Usuario usuario, OffsetDateTime ultimaEntrada, List<SessaoListada> sessoes,
                        String observacao) {}
}
