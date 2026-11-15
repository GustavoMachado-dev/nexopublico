package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingFilterDTO;
import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingResultDTO;
import br.dev.gfmachado.nexopublico.core.model.Expense;
import br.dev.gfmachado.nexopublico.core.model.AssessedExpense;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.presentation.request.DeputySpendingRequest;
import br.dev.gfmachado.nexopublico.presentation.response.DeputySpendingResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PageResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.stream.IntStream;

/** DeputySpendingRequest → DeputySpendingFilterDTO e DeputySpendingResultDTO → DeputySpendingResponse. */
@Component
public class DeputySpendingMapper {

    static final int DEFAULT_PAGE = 1;
    static final int DEFAULT_ITEMS = 20;

    private final DefaultPeriods defaults;

    public DeputySpendingMapper(DefaultPeriods defaults) {
        this.defaults = defaults;
    }

    public DeputySpendingFilterDTO toDto(int idCamara, DeputySpendingRequest r) {
        return new DeputySpendingFilterDTO(
                idCamara,
                r.ano() != null ? r.ano() : defaults.anoDespesas(),
                r.mes(),
                r.categoria(),
                r.pagina() != null ? r.pagina() : DEFAULT_PAGE,
                r.itens() != null ? r.itens() : DEFAULT_ITEMS);
    }

    public DeputySpendingResponse toResponse(DeputySpendingResultDTO r) {
        Page<AssessedExpense> p = r.entriesPage();
        return new DeputySpendingResponse(
                new DeputySpendingResponse.Deputy(r.deputado().idCamara(), r.deputado().nomeParlamentar()),
                new DeputySpendingResponse.DatePeriod(r.ano(), r.mes()),
                new DeputySpendingResponse.Summary(
                        brl(r.totalLiquido()), r.lancamentos(),
                        r.medianaCamaraAnual() == null ? null : brl(r.medianaCamaraAnual())),
                r.porCategoria().stream()
                        .map(c -> new DeputySpendingResponse.Category(
                                c.expenseKindId(), c.categoria(), brl(c.totalLiquido()), c.lancamentos()))
                        .toList(),
                IntStream.range(0, r.porMes().size())
                        .mapToObj(i -> new DeputySpendingResponse.MonthValue(i + 1, brl(r.porMes().get(i))))
                        .toList(),
                new PageResponse<>(
                        p.itens().stream().map(DeputySpendingMapper::entry).toList(),
                        p.pagina(), p.size(), p.total(), p.totalPaginas()));
    }

    private static DeputySpendingResponse.Entry entry(AssessedExpense a) {
        Expense d = a.expense();
        return new DeputySpendingResponse.Entry(
                d.dataDocumento(), d.mes(), d.expenseKindId(), d.categoria(), d.fornecedor(), d.cnpjCpf(),
                d.numDocumento(), brl(d.valorDocumento()), brl(d.valorGlosa()), brl(d.valorLiquido()),
                d.urlDocumento(), a.acimaDoPadrao());
    }

    /** Centavos → reais com 2 casas, sem erro de ponto flutuante. */
    static BigDecimal brl(long centavos) {
        return BigDecimal.valueOf(centavos, 2);
    }
}
