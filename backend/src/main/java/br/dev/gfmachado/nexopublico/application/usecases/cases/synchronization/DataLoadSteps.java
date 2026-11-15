package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Executa etapas de carga em sequência; na primeira falha ou recusa, registra e para (as seguintes dependem dela). */
final class DataLoadSteps {

    private static final Logger log = LoggerFactory.getLogger(DataLoadSteps.class);

    private DataLoadSteps() {}

    static List<DataLoadResultDTO> execute(List<Supplier<DataLoadResultDTO>> etapas) {
        return execute(etapas, r -> {});
    }

    /**
     * @param onStepCompleted chamado assim que cada etapa termina (concluída, pulada ou falha), para acompanhar o
     *                        progresso ao vivo. Roda na thread da carga; deve ser rápido e não lançar.
     */
    static List<DataLoadResultDTO> execute(List<Supplier<DataLoadResultDTO>> etapas,
                                            Consumer<DataLoadResultDTO> onStepCompleted) {
        List<DataLoadResultDTO> results = new ArrayList<>();
        for (Supplier<DataLoadResultDTO> etapa : etapas) {
            DataLoadResultDTO r;
            try {
                r = etapa.get();
            } catch (RuntimeException e) {
                log.error("Etapa de carga falhou; as seguintes não foram executadas", e);
                r = DataLoadResultDTO.failed(null, "etapa " + (results.size() + 1), null, Duration.ZERO, e.toString());
                results.add(r);
                onStepCompleted.accept(r);
                break;
            }
            results.add(r);
            onStepCompleted.accept(r);
            if (r.situacao() == DataLoadResultDTO.Situation.RECUSADA) {
                log.warn("Carga de {} ({}) recusada; as seguintes não foram executadas: {}", r.recurso(),
                        r.referencia(), r.erro());
                break;
            }
        }
        return results;
    }
}
