package br.dev.gfmachado.nexopublico.core.model.consulta;

import br.dev.gfmachado.nexopublico.core.model.LegislativeTerm;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Listas para filtros, busca global e situação dos dados. */
public final class ReferenceQueries {

    private ReferenceQueries() {}

    /** Valores válidos para os filtros da aplicação. */
    public record References(List<LegislativeTerm> legislaturas, List<Refs.Item> ufs, List<Refs.Item> partidos,
                              List<Refs.Item> temas, List<Refs.Item> categoriasDespesa,
                              List<Refs.Item> tiposProposicao, List<Refs.Item> situacoesProposicao,
                              List<Refs.Item> tiposEvento, List<Refs.Item> orgaos) {}

    public record GlobalSearch(List<Refs.Item> deputados, List<Refs.Item> proposicoes, List<Refs.Item> partidos,
                              List<Refs.Item> orgaos, List<Refs.Item> frentes, List<Refs.Item> fornecedores) {}

    /**
     * Última carga concluída de um conjunto (recurso e ano).
     *
     * @param cargaId Row de controle.carga.
     * @param origem  URL do arquivo da Câmara (ou da API, nas cargas pela API).
     * @param sha256  SHA-256 do arquivo carregado, em hexadecimal; null nas cargas pela API, que não têm arquivo.
     */
    public record LatestDataLoad(String recurso, Integer referencia, OffsetDateTime concluidaEm, Integer linhas, int cargaId,
                              String origem, String sha256) {}

    public record Totals(long deputados, long proposicoes, long votacoes, long votos, long despesas, long eventos) {}

    /**
     * @param datas Data mais recentes da base, referência dos períodos padrão (ver DefaultPeriod).
     */
    public record DataStatus(List<LatestDataLoad> cargas, Totals totais, DatabaseDates datas) {}

    /**
     * Dado mais recente de cada tipo na base; null quando não há nenhum.
     *
     * @param anoDespesas    Ano mais recente com despesas carregadas.
     * @param anoTramitacoes Ano mais recente com tramitações carregadas (análise de gargalos).
     */
    public record DatabaseDates(LocalDate ultimaVotacao, LocalDate ultimoEvento, Integer anoDespesas, Integer anoTramitacoes) {}

    /**
     * Situação da fonte para o aviso do site.
     *
     * @param dadosAtualizadosEm Última carga concluída de qualquer conjunto: até quando vão os dados exibidos.
     * @param recusas            Arquivos cuja última carga foi recusada (formato ou sanidade).
     * @param avisos             Arquivos cuja última carga concluída registrou diferença de cabeçalho.
     */
    public record SourceStatus(TargetState api, TargetState arquivos, OffsetDateTime dadosAtualizadosEm,
                                List<PendingItem> recusas, List<PendingItem> avisos) {}

    /**
     * @param estado      ONLINE, LENTA, INSTAVEL, FORA ou SEM_DADOS.
     * @param desde       Início da situação atual.
     * @param respondeuEm Última verificação bem-sucedida.
     * @param publicadoEm Quando a Câmara publicou o arquivo de referência (só para os arquivos).
     */
    public record TargetState(String estado, OffsetDateTime desde, OffsetDateTime verificadoEm, Integer latenciaMs,
                             String detalhe, OffsetDateTime respondeuEm, OffsetDateTime publicadoEm) {}

    /**
     * @param motivo         FORMATO ou SANIDADE nas recusas; null nos avisos.
     * @param ultimaBoaEm    Última carga concluída do mesmo arquivo: até quando vão os dados dele no site.
     */
    public record PendingItem(String recurso, Integer referencia, OffsetDateTime quando, String motivo, String mensagem,
                            OffsetDateTime ultimaBoaEm) {}

    /** O que o banco sabe das cargas, para compor {@link SourceStatus}. */
    public record DataLoadsStatus(OffsetDateTime dadosAtualizadosEm, List<PendingItem> recusas, List<PendingItem> avisos) {}

    public record DataLoad(int id, String fonte, String recurso, String origem, String status,
                        OffsetDateTime iniciadaEm, OffsetDateTime concluidaEm, Integer linhasLidas,
                        Integer linhasGravadas, String erro) {}
}
