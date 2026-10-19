package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.CargaRecusadaException;
import br.dev.gfmachado.nexopublico.core.model.NovaCarga;
import br.dev.gfmachado.nexopublico.core.model.ResultadoImportacao;
import br.dev.gfmachado.nexopublico.core.port.CargaPorta;
import br.dev.gfmachado.nexopublico.core.port.ImportacaoArquivoPorta;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.ArquivoBaixado;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.ArquivosCamaraClient;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.ArquivosCamaraClient.ArquivoIndisponivelException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Carrega um arquivo em massa (ELT):
 *   1. baixa e calcula o SHA-256; se o arquivo é idêntico ao da última carga concluída, para (SEM_MUDANCAS)
 *   2. abre a carga em controle.carga
 *   3. importa: COPY para a área temporária + script SQL do recurso, numa transação, com a validação de formato
 *      e de sanidade contra a última carga concluída do mesmo arquivo
 *   4. conclui a carga (ou registra a recusa ou a falha)
 */
@Component
public class CarregarArquivoUsecase implements Usecase<CarregarArquivoUsecase.Pedido, ResultadoCargaDTO> {

    /**
     * @param referencia Ano (Escopo.ANO), legislatura (Escopo.LEGISLATURA) ou null (Escopo.UNICO).
     * @param forcar     Recarrega mesmo que o arquivo não tenha mudado (ex.: depois de mudar um script).
     */
    public record Pedido(ArquivoCamara arquivo, Integer referencia, boolean forcar) {}

    private static final Logger log = LoggerFactory.getLogger(CarregarArquivoUsecase.class);

    private final ArquivosCamaraClient arquivos;
    private final CargaPorta cargas;
    private final ImportacaoArquivoPorta importacao;

    public CarregarArquivoUsecase(ArquivosCamaraClient arquivos, CargaPorta cargas, ImportacaoArquivoPorta importacao) {
        this.arquivos = arquivos;
        this.cargas = cargas;
        this.importacao = importacao;
    }

    @Override
    public ResultadoCargaDTO executar(Pedido pedido) {
        Instant inicio = Instant.now();
        ArquivoCamara arquivo = pedido.arquivo();
        Integer ref = pedido.referencia();
        String url = arquivos.url(arquivo.caminho(ref));

        // 1. download + hash
        ArquivoBaixado baixado;
        try {
            baixado = arquivos.baixar(url, arquivo.recurso());
        } catch (ArquivoIndisponivelException e) {
            log.warn("{} ({}): arquivo indisponível ({})", arquivo.recurso(), ref, e.getMessage());
            return ResultadoCargaDTO.indisponivel(arquivo.recurso(), ref, Duration.between(inicio, Instant.now()));
        }
        Optional<CargaPorta.UltimaCarga> anterior = cargas.ultimaConcluida(arquivo.recurso(), url);
        if (!pedido.forcar() && anterior.isPresent() && Arrays.equals(anterior.get().hash(), baixado.sha256())) {
            log.info("{} ({}): arquivo idêntico à última carga", arquivo.recurso(), ref);
            return ResultadoCargaDTO.semMudancas(arquivo.recurso(), ref, Duration.between(inicio, Instant.now()));
        }

        // 2. abre a carga
        int cargaId = cargas.iniciar(new NovaCarga(
                NovaCarga.FonteCarga.ARQUIVO_ANUAL, arquivo.recurso(), url, ArquivoCamara.VERSAO_SCRIPTS,
                arquivo.escopo() == ArquivoCamara.Escopo.ANO ? LocalDate.of(ref, 1, 1) : null,
                arquivo.escopo() == ArquivoCamara.Escopo.ANO ? LocalDate.of(ref, 12, 31) : null,
                baixado.sha256(), baixado.caminho().toString()));

        // 3. importação
        try (InputStream csv = Files.newInputStream(baixado.caminho())) {
            Map<String, Object> parametros = new HashMap<>();
            parametros.put("ano", arquivo.escopo() == ArquivoCamara.Escopo.ANO ? ref : null);
            parametros.put("legislatura", arquivo.escopo() == ArquivoCamara.Escopo.LEGISLATURA ? ref : null);
            ResultadoImportacao r = importacao.importar(arquivo.recurso(), csv, parametros, cargaId,
                    anterior.flatMap(a -> a.paraValidacao(ArquivoCamara.VERSAO_SCRIPTS)));

            // 4. conclui
            cargas.concluir(cargaId, r.linhasLidas(), r.linhasGravadas(), r.colunas(), r.aviso());
            if (r.aviso() != null) log.warn("{} ({}): {}", arquivo.recurso(), ref, r.aviso());
            Duration duracao = Duration.between(inicio, Instant.now());
            log.info("{} ({}): {} lidas, {} gravadas em {}", arquivo.recurso(), ref, r.linhasLidas(),
                    r.linhasGravadas(), duracao);
            return ResultadoCargaDTO.concluida(cargaId, arquivo.recurso(), ref, r.linhasLidas(), r.linhasGravadas(),
                    0, duracao);
        } catch (CargaRecusadaException e) {
            cargas.recusar(cargaId, e.motivo(), e.getMessage());
            log.warn("{} ({}): carga recusada ({}): {}", arquivo.recurso(), ref, e.motivo(), e.getMessage());
            return ResultadoCargaDTO.recusada(cargaId, arquivo.recurso(), ref, Duration.between(inicio, Instant.now()), e);
        } catch (IOException e) {
            cargas.falhar(cargaId, e.toString());
            throw new UncheckedIOException(e);
        } catch (RuntimeException e) {
            cargas.falhar(cargaId, causaRaiz(e));
            throw e;
        }
    }

    private static String causaRaiz(Throwable e) {
        Throwable c = e;
        while (c.getCause() != null && c.getCause() != c) c = c.getCause();
        return e == c ? e.toString() : e + " | causa: " + c;
    }
}
