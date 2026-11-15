package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Executa etapas de carga em sequência; na primeira falha ou recusa, registra e para (as seguintes dependem dela). */
final class EtapasDeCarga {

    private static final Logger log = LoggerFactory.getLogger(EtapasDeCarga.class);

    private EtapasDeCarga() {}

    static List<ResultadoCargaDTO> executar(List<Supplier<ResultadoCargaDTO>> etapas) {
        return executar(etapas, r -> {});
    }

    /**
     * @param aoConcluirEtapa chamado assim que cada etapa termina (concluída, pulada ou falha), para acompanhar o
     *                        progresso ao vivo. Roda na thread da carga; deve ser rápido e não lançar.
     */
    static List<ResultadoCargaDTO> executar(List<Supplier<ResultadoCargaDTO>> etapas,
                                            Consumer<ResultadoCargaDTO> aoConcluirEtapa) {
        List<ResultadoCargaDTO> resultados = new ArrayList<>();
        for (Supplier<ResultadoCargaDTO> etapa : etapas) {
            ResultadoCargaDTO r;
            try {
                r = etapa.get();
            } catch (RuntimeException e) {
                log.error("Etapa de carga falhou; as seguintes não foram executadas", e);
                r = ResultadoCargaDTO.falhou(null, "etapa " + (resultados.size() + 1), null, Duration.ZERO, e.toString());
                resultados.add(r);
                aoConcluirEtapa.accept(r);
                break;
            }
            resultados.add(r);
            aoConcluirEtapa.accept(r);
            if (r.situacao() == ResultadoCargaDTO.Situacao.RECUSADA) {
                log.warn("Carga de {} ({}) recusada; as seguintes não foram executadas: {}", r.recurso(),
                        r.referencia(), r.erro());
                break;
            }
        }
        return resultados;
    }
}
