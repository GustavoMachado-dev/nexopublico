package br.dev.gfmachado.nexopublico.presentation.scheduling;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.service.AlertsService;
import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import br.dev.gfmachado.nexopublico.presentation.mapping.Dates;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.LocalDate;
import java.time.Month;
import java.util.List;

/**
 * Adaptador de entrada das cargas automáticas (o equivalente do controller para o relógio).
 * Ligado só com nexopublico.agendamento.habilitado=true, para não baixar dados em ambiente de desenvolvimento.
 *
 *   diário  (05:30): arquivos do ano corrente, que a Câmara regenera de madrugada; em janeiro, também o
 *                    ano anterior, que ainda recebe dados de dezembro. Arquivos sem mudança são pulados.
 *                    Depois dele, com as contas ligadas, os alertas por e-mail (C2): enviados só ao fim da carga,
 *                    para que uma votação não vire alerta antes de os votos dela chegarem.
 *   semanal (domingo 04:00): cadastros (deputados, histórico, órgãos, frentes).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "nexopublico.agendamento.habilitado", havingValue = "true")
public class DataLoadScheduler {
    private static final Logger log = LoggerFactory.getLogger(DataLoadScheduler.class);

    private final SynchronizationService synchronization;
    private final ReferencesService references;
    private final AlertsService alertas;
    private final boolean contas;

    public DataLoadScheduler(SynchronizationService synchronization, ReferencesService references, AlertsService alertas,
                             @Value("${nexopublico.contas.habilitado:false}") boolean contas) {
        this.synchronization = synchronization;
        this.references = references;
        this.alertas = alertas;
        this.contas = contas;
    }

    @Scheduled(cron = "${nexopublico.agendamento.diario:0 30 5 * * *}", zone = "America/Sao_Paulo")
    public void daily() {
        LocalDate hoje = Dates.hoje();
        if (hoje.getMonth() == Month.JANUARY) execute("ano " + (hoje.getYear() - 1),
                () -> synchronization.loadYear(hoje.getYear() - 1, false));
        execute("ano " + hoje.getYear(), () -> synchronization.loadYear(hoje.getYear(), false));
        if (contas) sendAlerts(hoje);
    }

    private void sendAlerts(LocalDate hoje) {
        try {
            log.info("Alertas por e-mail: {}", alertas.send(hoje));
        } catch (RuntimeException e) {
            log.error("Alertas por e-mail falharam", e);
        }
    }

    @Scheduled(cron = "${nexopublico.agendamento.semanal:0 0 4 * * SUN}", zone = "America/Sao_Paulo")
    public void weekly() {
        execute("cadastros", () -> synchronization.loadRegistries(references.legislaturaAtual(), false));
    }

    private void execute(String nome, java.util.function.Supplier<List<DataLoadResultDTO>> carga) {
        try {
            List<DataLoadResultDTO> results = carga.get();
            long failures = results.stream().filter(r -> r.situacao() == DataLoadResultDTO.Situation.FALHOU).count();
            long concluidas = results.stream().filter(r -> r.situacao() == DataLoadResultDTO.Situation.CONCLUIDA).count();
            log.info("Carga agendada ({}): {} etapas, {} com dados novos, {} falhas", nome, results.size(),
                    concluidas, failures);
        } catch (SynchronizationService.DataLoadInProgressException e) {
            log.warn("Carga agendada ({}) pulada: já havia uma carga em andamento", nome);
        } catch (RuntimeException e) {
            log.error("Carga agendada ({}) falhou", nome, e);
        }
    }
}
