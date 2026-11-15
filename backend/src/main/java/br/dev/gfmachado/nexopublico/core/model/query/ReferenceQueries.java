package br.dev.gfmachado.nexopublico.core.model.query;

import br.dev.gfmachado.nexopublico.core.model.LegislativeTerm;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Listas para filtros, busca global e situação dos dados. */
public final class ReferenceQueries {

    private ReferenceQueries() {}

    /** Valores válidos para os filtros da aplicação. */
    public record References(List<LegislativeTerm> terms, List<Refs.Item> states, List<Refs.Item> parties,
                              List<Refs.Item> themes, List<Refs.Item> expenseCategories,
                              List<Refs.Item> proposalKinds, List<Refs.Item> proposalSituations,
                              List<Refs.Item> eventKinds, List<Refs.Item> bodies) {}

    public record GlobalSearch(List<Refs.Item> deputies, List<Refs.Item> proposals, List<Refs.Item> parties,
                              List<Refs.Item> bodies, List<Refs.Item> fronts, List<Refs.Item> suppliers) {}

    /**
     * Última carga concluída de um conjunto (recurso e ano).
     *
     * @param loadId Row de controle.carga.
     * @param origin  URL do arquivo da Câmara (ou da API, nas cargas pela API).
     * @param sha256  SHA-256 do arquivo carregado, em hexadecimal; null nas cargas pela API, que não têm arquivo.
     */
    public record LatestDataLoad(String resource, Integer reference, OffsetDateTime completedAt, Integer rows, int loadId,
                              String origin, String sha256) {}

    public record Totals(long deputies, long proposals, long votingEvents, long votes, long expenses, long events) {}

    /**
     * @param dates Data mais recentes da base, referência dos períodos padrão (ver DefaultPeriod).
     */
    public record DataStatus(List<LatestDataLoad> loads, Totals totals, DatabaseDates dates) {}

    /**
     * Dado mais recente de cada tipo na base; null quando não há nenhum.
     *
     * @param expensesYear    Ano mais recente com despesas carregadas.
     * @param proceedingsYear Ano mais recente com tramitações carregadas (análise de gargalos).
     */
    public record DatabaseDates(LocalDate lastVotingEvent, LocalDate lastEvent, Integer expensesYear, Integer proceedingsYear) {}

    /**
     * Situação da fonte para o aviso do site.
     *
     * @param dataUpdatedAt Última carga concluída de qualquer conjunto: até quando vão os dados exibidos.
     * @param rejections            Arquivos cuja última carga foi recusada (formato ou sanidade).
     * @param warnings             Arquivos cuja última carga concluída registrou diferença de cabeçalho.
     */
    public record SourceStatus(TargetState api, TargetState files, OffsetDateTime dataUpdatedAt,
                                List<PendingItem> rejections, List<PendingItem> warnings) {}

    /**
     * @param state      ONLINE, LENTA, INSTAVEL, FORA ou SEM_DADOS.
     * @param since       Início da situação atual.
     * @param respondedAt Última verificação bem-sucedida.
     * @param publishedAt Quando a Câmara publicou o arquivo de referência (só para os arquivos).
     */
    public record TargetState(String state, OffsetDateTime since, OffsetDateTime checkedAt, Integer latencyMs,
                             String detail, OffsetDateTime respondedAt, OffsetDateTime publishedAt) {}

    /**
     * @param reason         FORMATO ou SANIDADE nas recusas; null nos avisos.
     * @param lastGoodAt    Última carga concluída do mesmo arquivo: até quando vão os dados dele no site.
     */
    public record PendingItem(String resource, Integer reference, OffsetDateTime when, String reason, String message,
                            OffsetDateTime lastGoodAt) {}

    /** O que o banco sabe das cargas, para compor {@link SourceStatus}. */
    public record DataLoadsStatus(OffsetDateTime dataUpdatedAt, List<PendingItem> rejections, List<PendingItem> warnings) {}

    public record DataLoad(int id, String source, String resource, String origin, String status,
                        OffsetDateTime startedAt, OffsetDateTime completedAt, Integer rowsRead,
                        Integer rowsWritten, String error) {}
}
