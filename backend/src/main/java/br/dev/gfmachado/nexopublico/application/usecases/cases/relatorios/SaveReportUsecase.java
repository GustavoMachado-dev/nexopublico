package br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.Report;
import br.dev.gfmachado.nexopublico.core.port.conta.ReportPort;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Salva na conta um relatório gerado no navegador (spec C4, 6.8). Tetos: 100 relatórios por conta e 200 KB de
 * texto por relatório. Os dados enviados ao modelo não são guardados, só o endereço e a data de cada recorte.
 */
@Component
public class SaveReportUsecase implements Usecase<SaveReportUsecase.Input, Long> {

    public static final int MAXIMO_POR_CONTA = 100;
    static final int MAXIMO_BYTES = 200 * 1024;

    public record Input(long usuarioId, String titulo, String pedido, List<Report.DataSlice> recortes, String modelo, String esforco,
                         String versaoSistema, String texto, Map<String, Long> uso) {}

    private final ReportPort relatorios;

    public SaveReportUsecase(ReportPort relatorios) {
        this.relatorios = relatorios;
    }

    @Override
    public Long executar(Input p) {
        String texto = p.texto() == null ? "" : p.texto().strip();
        if (texto.isEmpty()) throw new InvalidDataException("texto", "O relatório está vazio.");
        if (texto.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES) throw new InvalidDataException("texto", "O relatório é grande demais para ser salvo.");
        if (p.pedido() == null || p.pedido().isBlank()) throw new InvalidDataException("pedido", "Pedido ausente.");
        // Claude: o id do modelo; outros provedores: "provedor:modelo", em que o modelo pode ter maiúsculas e barra
        // (ex.: "openrouter:meta-llama/Llama-3.3-70B-Instruct").
        if (p.modelo() == null || !p.modelo().matches("[A-Za-z0-9][A-Za-z0-9._:/-]{2,119}")) throw new InvalidDataException("modelo", "Modelo inválido.");
        List<Report.DataSlice> recortes = p.recortes() == null ? List.of() : p.recortes();
        if (recortes.stream().anyMatch(r -> r.fonte() == null || !r.fonte().startsWith("/api/"))) {
            throw new InvalidDataException("recortes", "Dados de origem inválidos.");
        }
        if (relatorios.contar(p.usuarioId()) >= MAXIMO_POR_CONTA) {
            throw new InvalidDataException("texto", "Você atingiu o número máximo de relatórios salvos. Exclua algum para salvar este.");
        }
        String titulo = p.titulo() == null || p.titulo().isBlank() ? p.pedido().strip() : p.titulo().strip();
        if (titulo.length() > 120) titulo = titulo.substring(0, 117).strip() + "...";
        return relatorios.salvar(p.usuarioId(), new Report(0, titulo, p.pedido().strip(), recortes, p.modelo(), p.esforco(),
                p.versaoSistema() == null ? "" : p.versaoSistema(), texto, p.uso(), null));
    }
}
