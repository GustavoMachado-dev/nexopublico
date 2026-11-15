package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Respostas das rotas internas de conta. */
public final class AccountResponse {

    private AccountResponse() {}

    /**
     * @param profile          Null só em contas criadas antes do perfil: o site o pede.
     * @param pendingAcceptance  A conta ainda não aceitou a versão vigente dos termos: o site pede o aceite.
     */
    public record User(long id, String email, @JsonProperty("criadoEm") OffsetDateTime createdOn, @JsonProperty("perfil") Profile profile, @JsonProperty("aceitePendente") boolean pendingAcceptance,
                          @JsonProperty("aceiteVersao") String acceptanceVersion, @JsonProperty("aceiteEm") OffsetDateTime acceptedAt) {}

    /** @param profile ESTUDANTE, PESQUISADOR, PROFESSOR, JORNALISTA, SERVIDOR_PUBLICO, CIDADAO ou OUTRO. */
    public record Profile(@JsonProperty("nome") String name, @JsonProperty("nascimento") LocalDate birth, @JsonProperty("uf") String stateCode, @JsonProperty("perfil") String profile) {}

    /** @param session Token da sessão: o site o guarda no cookie e não o mostra. */
    public record OpenSession(@JsonProperty("sessao") String session, @JsonProperty("expiraEm") OffsetDateTime expiresAt, @JsonProperty("usuario") User user) {}

    /** @param id Início do hash do token: identifica a sessão sem permitir usá-la. */
    public record ListedSession(String id, @JsonProperty("descricao") String description, @JsonProperty("criadaEm") OffsetDateTime createdAt, @JsonProperty("expiraEm") OffsetDateTime expiresAt, @JsonProperty("atual") boolean current) {}

    /**
     * @param kind DEPUTADO, PROPOSICAO, TEMA ou PLENARIO.
     * @param target Id da Câmara; vazio no Plenário.
     * @param name Nome para exibir; null se o item deixou de existir na base.
     */
    public record FollowedItem(@JsonProperty("tipo") String kind, @JsonProperty("alvo") String target, @JsonProperty("nome") String name, @JsonProperty("desde") OffsetDateTime since) {}

    /** @param frequency DIARIA, SEMANAL ou NENHUMA. @param max Itens que a conta pode seguir. */
    public record Following(@JsonProperty("frequencia") String frequency, @JsonProperty("itens") List<FollowedItem> items, @JsonProperty("maximo") int max) {}

    /** @param prefix Início da chave, para reconhecê-la. @param lastUsed Com precisão de cerca de um minuto. */
    public record ApiKey(long id, @JsonProperty("nome") String name, @JsonProperty("prefixo") String prefix, @JsonProperty("criadaEm") OffsetDateTime createdAt, @JsonProperty("ultimoUso") OffsetDateTime lastUsed) {}

    /** @param key A chave inteira: mostrada só agora. */
    public record CreatedKey(long id, @JsonProperty("chave") String key, @JsonProperty("prefixo") String prefix) {}

    /** Usage das chaves de API na janela de {@code dias} dias. @param total requisições somadas de todas as chaves. */
    public record AccountUsage(@JsonProperty("dias") int days, long total, @JsonProperty("chaves") List<KeyUsage> keys) {}

    /** @param total requisições da chave na janela. @param series uso por dia (só os dias com requisições). */
    public record KeyUsage(long id, @JsonProperty("nome") String name, @JsonProperty("prefixo") String prefix, long total, @JsonProperty("serie") List<DailyUsage> series) {}

    public record DailyUsage(@JsonProperty("dia") String day, @JsonProperty("requisicoes") long requestCount) {}

    public record ReportSummary(long id, @JsonProperty("titulo") String title, @JsonProperty("modelo") String model, @JsonProperty("criadoEm") OffsetDateTime createdOn) {}

    /** @param slices Endereço na API e data da carga dos dados enviados ao modelo. @param usage Tokens informados pelo provedor. */
    public record SavedReport(long id, @JsonProperty("titulo") String title, @JsonProperty("pedido") String input, @JsonProperty("recortes") List<DataSlice> slices, @JsonProperty("modelo") String model, @JsonProperty("esforco") String effort,
                                 @JsonProperty("versaoSistema") String systemVersion, @JsonProperty("texto") String text, @JsonProperty("uso") java.util.Map<String, Long> usage, @JsonProperty("criadoEm") OffsetDateTime createdOn) {}

    public record DataSlice(@JsonProperty("fonte") String source, @JsonProperty("carga") String load) {}

    /** @param exportedAt Momento da exportação. */
    public record Data(@JsonProperty("exportadoEm") OffsetDateTime exportedAt, @JsonProperty("usuario") User user, @JsonProperty("ultimaEntrada") OffsetDateTime lastSignIn, @JsonProperty("sessoes") List<ListedSession> sessions,
                        @JsonProperty("alertas") Following alerts, @JsonProperty("relatorios") List<SavedReport> reports, @JsonProperty("chaves") List<ApiKey> keys, @JsonProperty("observacao") String note) {}
}
