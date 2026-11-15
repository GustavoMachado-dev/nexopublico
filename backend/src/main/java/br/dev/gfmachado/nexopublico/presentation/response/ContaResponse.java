package br.dev.gfmachado.nexopublico.presentation.response;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Respostas das rotas internas de conta. */
public final class ContaResponse {

    private ContaResponse() {}

    /**
     * @param perfil          Null só em contas criadas antes do perfil: o site o pede.
     * @param aceitePendente  A conta ainda não aceitou a versão vigente dos termos: o site pede o aceite.
     */
    public record Usuario(long id, String email, OffsetDateTime criadoEm, Perfil perfil, boolean aceitePendente,
                          String aceiteVersao, OffsetDateTime aceiteEm) {}

    /** @param perfil ESTUDANTE, PESQUISADOR, PROFESSOR, JORNALISTA, SERVIDOR_PUBLICO, CIDADAO ou OUTRO. */
    public record Perfil(String nome, LocalDate nascimento, String uf, String perfil) {}

    /** @param sessao Token da sessão: o site o guarda no cookie e não o mostra. */
    public record SessaoAberta(String sessao, OffsetDateTime expiraEm, Usuario usuario) {}

    /** @param id Início do hash do token: identifica a sessão sem permitir usá-la. */
    public record SessaoListada(String id, String descricao, OffsetDateTime criadaEm, OffsetDateTime expiraEm, boolean atual) {}

    /**
     * @param tipo DEPUTADO, PROPOSICAO, TEMA ou PLENARIO.
     * @param alvo Id da Câmara; vazio no Plenário.
     * @param nome Nome para exibir; null se o item deixou de existir na base.
     */
    public record ItemSeguido(String tipo, String alvo, String nome, OffsetDateTime desde) {}

    /** @param frequencia DIARIA, SEMANAL ou NENHUMA. @param maximo Itens que a conta pode seguir. */
    public record Seguindo(String frequencia, List<ItemSeguido> itens, int maximo) {}

    /** @param prefixo Início da chave, para reconhecê-la. @param ultimoUso Com precisão de cerca de um minuto. */
    public record ChaveApi(long id, String nome, String prefixo, OffsetDateTime criadaEm, OffsetDateTime ultimoUso) {}

    /** @param chave A chave inteira: mostrada só agora. */
    public record ChaveCriada(long id, String chave, String prefixo) {}

    /** Uso das chaves de API na janela de {@code dias} dias. @param total requisições somadas de todas as chaves. */
    public record UsoConta(int dias, long total, List<UsoChave> chaves) {}

    /** @param total requisições da chave na janela. @param serie uso por dia (só os dias com requisições). */
    public record UsoChave(long id, String nome, String prefixo, long total, List<UsoDia> serie) {}

    public record UsoDia(String dia, long requisicoes) {}

    public record RelatorioResumo(long id, String titulo, String modelo, OffsetDateTime criadoEm) {}

    /** @param recortes Endereço na API e data da carga dos dados enviados ao modelo. @param uso Tokens informados pelo provedor. */
    public record RelatorioSalvo(long id, String titulo, String pedido, List<Recorte> recortes, String modelo, String esforco,
                                 String versaoSistema, String texto, java.util.Map<String, Long> uso, OffsetDateTime criadoEm) {}

    public record Recorte(String fonte, String carga) {}

    /** @param exportadoEm Momento da exportação. */
    public record Dados(OffsetDateTime exportadoEm, Usuario usuario, OffsetDateTime ultimaEntrada, List<SessaoListada> sessoes,
                        Seguindo alertas, List<RelatorioSalvo> relatorios, List<ChaveApi> chaves, String observacao) {}
}
