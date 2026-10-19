package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.application.mapping.CotaRawMapper;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.CargaRecusadaException;
import br.dev.gfmachado.nexopublico.core.model.EstatisticaCategoria;
import br.dev.gfmachado.nexopublico.core.model.LancamentoCota;
import br.dev.gfmachado.nexopublico.core.model.NovaCarga;
import br.dev.gfmachado.nexopublico.core.port.CargaPorta;
import br.dev.gfmachado.nexopublico.core.port.DespesaPorta;
import br.dev.gfmachado.nexopublico.core.port.ResumoGastosPorta;
import br.dev.gfmachado.nexopublico.core.rule.AvaliacaoGasto;
import br.dev.gfmachado.nexopublico.core.rule.ValidacaoCarga;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.ArquivoCotaClient;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.ArquivosCamaraClient;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.ArquivoBaixado;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.CotaArquivoRaw;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Carrega um ano de despesas a partir do arquivo anual da cota parlamentar.
 *
 * Pipeline:
 *   1. baixa o arquivo e calcula o SHA-256; se for igual ao da última carga concluída, para aqui
 *   2. abre a carga em controle.carga
 *   3. lê o CSV em fluxo, converte cada linha (ignora lançamentos de lideranças) e substitui o ano no banco
 *   4. calcula a estatística de cada categoria (mediana, MAD, p90) em memória
 *   5. recalcula os resumos do ano no esquema leitura
 *   6. conclui a carga (ou registra a falha)
 *
 * Cada etapa de gravação é atômica; a carga só fica CONCLUIDA depois de todas.
 */
@Component
public class CarregarDespesasAnoUsecase implements Usecase<Integer, ResultadoCargaDTO> {

    static final String RECURSO = "despesas";
    private static final Logger log = LoggerFactory.getLogger(CarregarDespesasAnoUsecase.class);

    private final ArquivoCotaClient arquivo;
    private final CargaPorta cargas;
    private final DespesaPorta despesas;
    private final ResumoGastosPorta resumos;

    public CarregarDespesasAnoUsecase(ArquivoCotaClient arquivo, CargaPorta cargas, DespesaPorta despesas,
                                      ResumoGastosPorta resumos) {
        this.arquivo = arquivo;
        this.cargas = cargas;
        this.despesas = despesas;
        this.resumos = resumos;
    }

    @Override
    public ResultadoCargaDTO executar(Integer ano) {
        Instant inicio = Instant.now();
        LocalDate referenciaInicio = LocalDate.of(ano, 1, 1);

        // 1. download + hash
        ArquivoBaixado baixado;
        try {
            baixado = arquivo.baixar(ano);
        } catch (ArquivosCamaraClient.ArquivoIndisponivelException e) {
            log.warn("Despesas de {}: arquivo indisponível ({})", ano, e.getMessage());
            return ResultadoCargaDTO.indisponivel(RECURSO, ano, Duration.between(inicio, Instant.now()));
        }
        Optional<CargaPorta.UltimaCarga> anterior = cargas.ultimaConcluida(RECURSO, baixado.url());
        if (anterior.isPresent() && Arrays.equals(anterior.get().hash(), baixado.sha256())) {
            log.info("Despesas de {}: arquivo idêntico à última carga, nada a fazer", ano);
            return ResultadoCargaDTO.semMudancas(RECURSO, ano, Duration.between(inicio, Instant.now()));
        }

        // 2. abre a carga
        int cargaId = cargas.iniciar(new NovaCarga(
                NovaCarga.FonteCarga.ARQUIVO_ANUAL, RECURSO, baixado.url(), CotaRawMapper.VERSAO,
                referenciaInicio, LocalDate.of(ano, 12, 31), baixado.sha256(), baixado.caminho().toString()));

        try {
            // 3. leitura em fluxo + conversão + substituição do ano
            AtomicInteger lidas = new AtomicInteger();
            AtomicInteger ignoradas = new AtomicInteger();
            int gravadas;
            try (Stream<CotaArquivoRaw> linhas = arquivo.ler(baixado.caminho())) {
                Stream<LancamentoCota> lancamentos = linhas
                        .peek(l -> lidas.incrementAndGet())
                        .map(CotaRawMapper::toLancamento)
                        .flatMap(o -> {
                            if (o.isEmpty()) ignoradas.incrementAndGet();
                            return o.stream();
                        });
                // Antes do commit: se o conversor descartou lançamentos demais, o ano continua como estava.
                Optional<ValidacaoCarga.Anterior> base = anterior.flatMap(a -> a.paraValidacao(CotaRawMapper.VERSAO));
                gravadas = despesas.substituirAno(ano, lancamentos, cargaId,
                        n -> ValidacaoCarga.verificarSanidade(lidas.get(), n, base));
            }

            // 4. estatística por categoria, em memória
            List<EstatisticaCategoria> estatisticas = despesas.valoresPorCategoria(ano).entrySet().stream()
                    .map(e -> AvaliacaoGasto.calcular(e.getKey(), e.getValue()))
                    .toList();

            // 5. resumos
            resumos.recalcularAno(ano, estatisticas);

            // 6. conclui
            cargas.concluir(cargaId, lidas.get(), gravadas);
            Duration duracao = Duration.between(inicio, Instant.now());
            log.info("Despesas de {}: {} lidas, {} gravadas, {} ignoradas em {}", ano, lidas.get(), gravadas,
                    ignoradas.get(), duracao);
            return ResultadoCargaDTO.concluida(cargaId, RECURSO, ano, lidas.get(), gravadas, ignoradas.get(), duracao);
        } catch (CargaRecusadaException e) {
            cargas.recusar(cargaId, e.motivo(), e.getMessage());
            log.warn("Despesas de {}: carga recusada ({}): {}", ano, e.motivo(), e.getMessage());
            return ResultadoCargaDTO.recusada(cargaId, RECURSO, ano, Duration.between(inicio, Instant.now()), e);
        } catch (RuntimeException e) {
            cargas.falhar(cargaId, e.toString());
            throw e;
        }
    }
}
