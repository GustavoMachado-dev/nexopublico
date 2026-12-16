package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Responses of the internal account routes. */
public final class AccountResponse {

    private AccountResponse() {}

    /**
     * @param profile           Null only for accounts created before the profile existed: the site asks for it.
     * @param pendingAcceptance The account has not yet accepted the current terms version: the site asks for it.
     */
    public record User(long id, String email, @JsonProperty("criadoEm") OffsetDateTime createdOn, @JsonProperty("perfil") Profile profile, @JsonProperty("aceitePendente") boolean pendingAcceptance,
                          @JsonProperty("aceiteVersao") String acceptanceVersion, @JsonProperty("aceiteEm") OffsetDateTime acceptedAt) {}

    /** @param profile ESTUDANTE, PESQUISADOR, PROFESSOR, JORNALISTA, SERVIDOR_PUBLICO, CIDADAO or OUTRO. */
    public record Profile(@JsonProperty("nome") String name, @JsonProperty("nascimento") LocalDate birth, @JsonProperty("uf") String stateCode, @JsonProperty("perfil") String profile) {}

    /** @param session Session token: the site keeps it in the cookie and does not show it. */
    public record OpenSession(@JsonProperty("sessao") String session, @JsonProperty("expiraEm") OffsetDateTime expiresAt, @JsonProperty("usuario") User user) {}

    /** @param id Beginning of the token hash: identifies the session without allowing it to be used. */
    public record ListedSession(String id, @JsonProperty("descricao") String description, @JsonProperty("criadaEm") OffsetDateTime createdAt, @JsonProperty("expiraEm") OffsetDateTime expiresAt, @JsonProperty("atual") boolean current) {}

    /**
     * @param kind   DEPUTADO, PROPOSICAO, TEMA or PLENARIO.
     * @param target Chamber id; empty for the Plenary.
     * @param name   Display name; null if the item no longer exists in the database.
     * @param sex    The deputy's sex ("M" or "F"), for the title on the site; null for the other kinds.
     * @param news   Recent news of the item, the most recent first.
     */
    public record FollowedItem(@JsonProperty("tipo") String kind, @JsonProperty("alvo") String target, @JsonProperty("nome") String name, @JsonProperty("sexo") String sex, @JsonProperty("desde") OffsetDateTime since, @JsonProperty("novidades") List<News> news) {}

    /**
     * @param kind    VOTO, AUTORIA, COAUTORIA, PROPOSICAO, TRAMITACAO or VOTACAO.
     * @param text    The fact as one sentence (the parts below, joined).
     * @param title   Proposal ("PL 5826/2026") or proceeding kind; null when there is none.
     * @param summary Proposal summary, voting event description or dispatch, in full.
     * @param vote    The deputy's vote; only in VOTO.
     * @param outcome APROVADA, REJEITADA, TEXTO_MANTIDO or TEXTO_SUPRIMIDO; null when unknown or not a vote.
     * @param body    Acronym of the body; null when not applicable.
     * @param path    Site page with the fact (e.g. "/votacoes/2355879-47").
     */
    public record News(@JsonProperty("data") LocalDate date, @JsonProperty("tipo") String kind, @JsonProperty("texto") String text, @JsonProperty("titulo") String title, @JsonProperty("resumo") String summary,
                       @JsonProperty("voto") String vote, @JsonProperty("resultado") String outcome, @JsonProperty("orgao") String body, @JsonProperty("caminho") String path) {}

    /** @param max Items the account can follow. */
    public record Following(@JsonProperty("itens") List<FollowedItem> items, @JsonProperty("maximo") int max) {}

    /** @param prefix Beginning of the key, to recognize it. @param lastUsed Accurate to about one minute. */
    public record ApiKey(long id, @JsonProperty("nome") String name, @JsonProperty("prefixo") String prefix, @JsonProperty("criadaEm") OffsetDateTime createdAt, @JsonProperty("ultimoUso") OffsetDateTime lastUsed) {}

    /** @param key The full key: shown only now. */
    public record CreatedKey(long id, @JsonProperty("chave") String key, @JsonProperty("prefixo") String prefix) {}

    /** API key usage over a window of {@code dias} days. @param total requests summed over all keys. */
    public record AccountUsage(@JsonProperty("dias") int days, long total, @JsonProperty("chaves") List<KeyUsage> keys) {}

    /** @param total requests of the key in the window. @param series usage per day (only days with requests). */
    public record KeyUsage(long id, @JsonProperty("nome") String name, @JsonProperty("prefixo") String prefix, long total, @JsonProperty("serie") List<DailyUsage> series) {}

    public record DailyUsage(@JsonProperty("dia") String day, @JsonProperty("requisicoes") long requestCount) {}

    /** @param exportedAt Moment of the export. */
    public record Data(@JsonProperty("exportadoEm") OffsetDateTime exportedAt, @JsonProperty("usuario") User user, @JsonProperty("ultimaEntrada") OffsetDateTime lastSignIn, @JsonProperty("sessoes") List<ListedSession> sessions,
                        @JsonProperty("alertas") Following alerts, @JsonProperty("chaves") List<ApiKey> keys, @JsonProperty("observacao") String note) {}
}
