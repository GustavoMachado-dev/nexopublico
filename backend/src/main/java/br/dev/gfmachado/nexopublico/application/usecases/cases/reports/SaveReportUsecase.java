package br.dev.gfmachado.nexopublico.application.usecases.cases.reports;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.Report;
import br.dev.gfmachado.nexopublico.core.port.account.ReportPort;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Saves to the account a report generated in the browser (spec C4, 6.8). Caps: 100 reports per account and 200 KB of
 * text per report. The data sent to the model is not stored, only the address and date of each data slice.
 */
@Component
public class SaveReportUsecase implements Usecase<SaveReportUsecase.Input, Long> {

    public static final int MAX_PER_ACCOUNT = 100;
    static final int MAX_BYTES = 200 * 1024;

    public record Input(long userId, String title, String input, List<Report.DataSlice> slices, String model, String effort,
                         String systemVersion, String text, Map<String, Long> usage) {}

    private final ReportPort reports;

    public SaveReportUsecase(ReportPort reports) {
        this.reports = reports;
    }

    @Override
    public Long execute(Input p) {
        String text = p.text() == null ? "" : p.text().strip();
        if (text.isEmpty()) throw new InvalidDataException("texto", "O relatório está vazio.");
        if (text.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) throw new InvalidDataException("texto", "O relatório é grande demais para ser salvo.");
        if (p.input() == null || p.input().isBlank()) throw new InvalidDataException("pedido", "Pedido ausente.");
        // Claude: the model id; other providers: "provider:model", where the model may have uppercase letters and a
        // slash (e.g. "openrouter:meta-llama/Llama-3.3-70B-Instruct").
        if (p.model() == null || !p.model().matches("[A-Za-z0-9][A-Za-z0-9._:/-]{2,119}")) throw new InvalidDataException("modelo", "Modelo inválido.");
        List<Report.DataSlice> slices = p.slices() == null ? List.of() : p.slices();
        if (slices.stream().anyMatch(r -> r.source() == null || !r.source().startsWith("/api/"))) {
            throw new InvalidDataException("recortes", "Dados de origem inválidos.");
        }
        if (reports.count(p.userId()) >= MAX_PER_ACCOUNT) {
            throw new InvalidDataException("texto", "Você atingiu o número máximo de relatórios salvos. Exclua algum para salvar este.");
        }
        String title = p.title() == null || p.title().isBlank() ? p.input().strip() : p.title().strip();
        if (title.length() > 120) title = title.substring(0, 117).strip() + "...";
        return reports.save(p.userId(), new Report(0, title, p.input().strip(), slices, p.model(), p.effort(),
                p.systemVersion() == null ? "" : p.systemVersion(), text, p.usage(), null));
    }
}
