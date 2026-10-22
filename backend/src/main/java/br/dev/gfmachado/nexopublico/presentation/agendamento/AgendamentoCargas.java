package br.dev.gfmachado.nexopublico.presentation.agendamento;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.application.service.AlertasService;
import br.dev.gfmachado.nexopublico.application.service.ReferenciasService;
import br.dev.gfmachado.nexopublico.application.service.SincronizacaoService;
import br.dev.gfmachado.nexopublico.presentation.mapping.Datas;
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
public class AgendamentoCargas {

    private static final Logger log = LoggerFactory.getLogger(AgendamentoCargas.class);

    private final SincronizacaoService sincronizacao;
    private final ReferenciasService referencias;
    private final AlertasService alertas;
    private final boolean contas;

    public AgendamentoCargas(SincronizacaoService sincronizacao, ReferenciasService referencias, AlertasService alertas,
                             @Value("${nexopublico.contas.habilitado:false}") boolean contas) {
        this.sincronizacao = sincronizacao;
        this.referencias = referencias;
        this.alertas = alertas;
        this.contas = contas;
    }

    @Scheduled(cron = "${nexopublico.agendamento.diario:0 30 5 * * *}", zone = "America/Sao_Paulo")
    public void diario() {
        LocalDate hoje = Datas.hoje();
        if (hoje.getMonth() == Month.JANUARY) executar("ano " + (hoje.getYear() - 1),
                () -> sincronizacao.carregarAno(hoje.getYear() - 1, false));
        executar("ano " + hoje.getYear(), () -> sincronizacao.carregarAno(hoje.getYear(), false));
        if (contas) enviarAlertas(hoje);
    }

    private void enviarAlertas(LocalDate hoje) {
        try {
            log.info("Alertas por e-mail: {}", alertas.enviar(hoje));
        } catch (RuntimeException e) {
            log.error("Alertas por e-mail falharam", e);
        }
    }

    @Scheduled(cron = "${nexopublico.agendamento.semanal:0 0 4 * * SUN}", zone = "America/Sao_Paulo")
    public void semanal() {
        executar("cadastros", () -> sincronizacao.carregarCadastros(referencias.legislaturaAtual(), false));
    }

    private void executar(String nome, java.util.function.Supplier<List<ResultadoCargaDTO>> carga) {
        try {
            List<ResultadoCargaDTO> resultados = carga.get();
            long falhas = resultados.stream().filter(r -> r.situacao() == ResultadoCargaDTO.Situacao.FALHOU).count();
            long concluidas = resultados.stream().filter(r -> r.situacao() == ResultadoCargaDTO.Situacao.CONCLUIDA).count();
            log.info("Carga agendada ({}): {} etapas, {} com dados novos, {} falhas", nome, resultados.size(),
                    concluidas, falhas);
        } catch (SincronizacaoService.CargaEmAndamentoException e) {
            log.warn("Carga agendada ({}) pulada: já havia uma carga em andamento", nome);
        } catch (RuntimeException e) {
            log.error("Carga agendada ({}) falhou", nome, e);
        }
    }
}
