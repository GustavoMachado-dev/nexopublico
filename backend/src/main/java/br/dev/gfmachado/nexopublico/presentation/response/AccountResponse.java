package br.dev.gfmachado.nexopublico.presentation.response;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Respostas das rotas internas de conta. */
public final class AccountResponse {

    private AccountResponse() {}

    /**
     * @param perfil          Null só em contas criadas antes do perfil: o site o pede.
     * @param aceitePendente  A conta ainda não aceitou a versão vigente dos termos: o site pede o aceite.
     */
    public record User(long id, String email, OffsetDateTime criadoEm, Profile perfil, boolean aceitePendente,
                          String aceiteVersao, OffsetDateTime aceiteEm) {}

    /** @param perfil ESTUDANTE, PESQUISADOR, PROFESSOR, JORNALISTA, SERVIDOR_PUBLICO, CIDADAO ou OUTRO. */
    public record Profile(String nome, LocalDate nascimento, String uf, String perfil) {}

    /** @param sessao Token da sessão: o site o guarda no cookie e não o mostra. */
    public record OpenSession(String sessao, OffsetDateTime expiraEm, User usuario) {}

    /** @param id Início do hash do token: identifica a sessão sem permitir usá-la. */
    public record ListedSession(String id, String descricao, OffsetDateTime criadaEm, OffsetDateTime expiraEm, boolean atual) {}

    /**
     * @param tipo DEPUTADO, PROPOSICAO, TEMA ou PLENARIO.
     * @param alvo Id da Câmara; vazio no Plenário.
     * @param nome Nome para exibir; null se o item deixou de existir na base.
     */
    public record FollowedItem(String tipo, String alvo, String nome, OffsetDateTime desde) {}

    /** @param frequencia DIARIA, SEMANAL ou NENHUMA. @param maximo Itens que a conta pode seguir. */
    public record Following(String frequencia, List<FollowedItem> itens, int maximo) {}

    /** @param prefixo Início da chave, para reconhecê-la. @param ultimoUso Com precisão de cerca de um minuto. */
    public record ApiKey(long id, String nome, String prefixo, OffsetDateTime criadaEm, OffsetDateTime ultimoUso) {}

    /** @param chave A chave inteira: mostrada só agora. */
    public record CreatedKey(long id, String chave, String prefixo) {}

    /** Usage das chaves de API na janela de {@code dias} dias. @param total requisições somadas de todas as chaves. */
    public record AccountUsage(int dias, long total, List<KeyUsage> chaves) {}

    /** @param total requisições da chave na janela. @param serie uso por dia (só os dias com requisições). */
    public record KeyUsage(long id, String nome, String prefixo, long total, List<DailyUsage> serie) {}

    public record DailyUsage(String dia, long requisicoes) {}

    public record ReportSummary(long id, String titulo, String modelo, OffsetDateTime criadoEm) {}

    /** @param recortes Endereço na API e data da carga dos dados enviados ao modelo. @param uso Tokens informados pelo provedor. */
    public record SavedReport(long id, String titulo, String pedido, List<DataSlice> recortes, String modelo, String esforco,
                                 String versaoSistema, String texto, java.util.Map<String, Long> uso, OffsetDateTime criadoEm) {}

    public record DataSlice(String fonte, String carga) {}

    /** @param exportadoEm Momento da exportação. */
    public record Data(OffsetDateTime exportadoEm, User usuario, OffsetDateTime ultimaEntrada, List<ListedSession> sessoes,
                        Following alertas, List<SavedReport> relatorios, List<ApiKey> chaves, String observacao) {}
}
