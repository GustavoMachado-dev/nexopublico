package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.model.NewDataLoad;
import br.dev.gfmachado.nexopublico.core.model.ImportResult;
import br.dev.gfmachado.nexopublico.core.port.DataLoadPort;
import br.dev.gfmachado.nexopublico.core.port.FileImportPort;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.DownloadedFile;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.ChamberFilesClient;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.ChamberFilesClient.FileUnavailableException;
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
public class LoadFileUsecase implements Usecase<LoadFileUsecase.Input, DataLoadResultDTO> {

    /**
     * @param referencia Ano (Scope.ANO), legislatura (Scope.LEGISLATURA) ou null (Scope.UNICO).
     * @param forcar     Recarrega mesmo que o arquivo não tenha mudado (ex.: depois de mudar um script).
     */
    public record Input(ChamberFile arquivo, Integer referencia, boolean forcar) {}

    private static final Logger log = LoggerFactory.getLogger(LoadFileUsecase.class);

    private final ChamberFilesClient arquivos;
    private final DataLoadPort cargas;
    private final FileImportPort importacao;

    public LoadFileUsecase(ChamberFilesClient arquivos, DataLoadPort cargas, FileImportPort importacao) {
        this.arquivos = arquivos;
        this.cargas = cargas;
        this.importacao = importacao;
    }

    @Override
    public DataLoadResultDTO executar(Input pedido) {
        Instant inicio = Instant.now();
        ChamberFile arquivo = pedido.arquivo();
        Integer ref = pedido.referencia();
        String url = arquivos.url(arquivo.caminho(ref));

        // 1. download + hash
        DownloadedFile baixado;
        try {
            baixado = arquivos.baixar(url, arquivo.recurso());
        } catch (FileUnavailableException e) {
            log.warn("{} ({}): arquivo indisponível ({})", arquivo.recurso(), ref, e.getMessage());
            return DataLoadResultDTO.indisponivel(arquivo.recurso(), ref, Duration.between(inicio, Instant.now()));
        }
        Optional<DataLoadPort.LatestDataLoad> anterior = cargas.ultimaConcluida(arquivo.recurso(), url);
        if (!pedido.forcar() && anterior.isPresent() && Arrays.equals(anterior.get().hash(), baixado.sha256())) {
            log.info("{} ({}): arquivo idêntico à última carga", arquivo.recurso(), ref);
            return DataLoadResultDTO.semMudancas(arquivo.recurso(), ref, Duration.between(inicio, Instant.now()));
        }

        // 2. abre a carga
        int cargaId = cargas.iniciar(new NewDataLoad(
                NewDataLoad.LoadSource.ARQUIVO_ANUAL, arquivo.recurso(), url, ChamberFile.VERSAO_SCRIPTS,
                arquivo.escopo() == ChamberFile.Scope.ANO ? LocalDate.of(ref, 1, 1) : null,
                arquivo.escopo() == ChamberFile.Scope.ANO ? LocalDate.of(ref, 12, 31) : null,
                baixado.sha256(), baixado.caminho().toString()));

        // 3. importação
        try (InputStream csv = Files.newInputStream(baixado.caminho())) {
            Map<String, Object> parametros = new HashMap<>();
            parametros.put("ano", arquivo.escopo() == ChamberFile.Scope.ANO ? ref : null);
            parametros.put("legislatura", arquivo.escopo() == ChamberFile.Scope.LEGISLATURA ? ref : null);
            ImportResult r = importacao.importar(arquivo.recurso(), csv, parametros, cargaId,
                    anterior.flatMap(a -> a.paraValidacao(ChamberFile.VERSAO_SCRIPTS)));

            // 4. conclui
            cargas.concluir(cargaId, r.linhasLidas(), r.linhasGravadas(), r.colunas(), r.aviso());
            if (r.aviso() != null) log.warn("{} ({}): {}", arquivo.recurso(), ref, r.aviso());
            Duration duracao = Duration.between(inicio, Instant.now());
            log.info("{} ({}): {} lidas, {} gravadas em {}", arquivo.recurso(), ref, r.linhasLidas(),
                    r.linhasGravadas(), duracao);
            return DataLoadResultDTO.concluida(cargaId, arquivo.recurso(), ref, r.linhasLidas(), r.linhasGravadas(),
                    0, duracao);
        } catch (DataLoadRejectedException e) {
            cargas.recusar(cargaId, e.motivo(), e.getMessage());
            log.warn("{} ({}): carga recusada ({}): {}", arquivo.recurso(), ref, e.motivo(), e.getMessage());
            return DataLoadResultDTO.recusada(cargaId, arquivo.recurso(), ref, Duration.between(inicio, Instant.now()), e);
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
