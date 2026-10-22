package br.dev.gfmachado.nexopublico.presentation.response;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Respostas das rotas internas de conta. */
public final class ContaResponse {

    private ContaResponse() {}

    /** @param perfil Null só em contas criadas antes do perfil: o site o pede. */
    public record Usuario(long id, String email, OffsetDateTime criadoEm, Perfil perfil) {}

    /** @param perfil ESTUDANTE, PESQUISADOR, PROFESSOR, JORNALISTA, SERVIDOR_PUBLICO, CIDADAO ou OUTRO. */
    public record Perfil(String nome, LocalDate nascimento, String uf, String perfil) {}

    /** @param sessao Token da sessão: o site o guarda no cookie e não o mostra. */
    public record SessaoAberta(String sessao, OffsetDateTime expiraEm, Usuario usuario) {}

    /** @param id Início do hash do token: identifica a sessão sem permitir usá-la. */
    public record SessaoListada(String id, String descricao, OffsetDateTime criadaEm, OffsetDateTime expiraEm, boolean atual) {}

    /** @param exportadoEm Momento da exportação. */
    public record Dados(OffsetDateTime exportadoEm, Usuario usuario, OffsetDateTime ultimaEntrada, List<SessaoListada> sessoes,
                        String observacao) {}
}
