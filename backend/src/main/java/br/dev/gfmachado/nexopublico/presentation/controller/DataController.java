package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.DatasetExportService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.export.OpenDatasetExportUsecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.presentation.api.DataApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.DataMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.Dates;
import br.dev.gfmachado.nexopublico.presentation.response.DataResponse;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
public class DataController implements DataApi {

    private static final Pattern FILE = Pattern.compile("(\\d{4})\\.csv\\.gz");

    private final DatasetExportService service;

    public DataController(DatasetExportService service) {
        this.service = service;
    }

    @Override
    public DataResponse.Catalog catalog() {
        return DataMapper.catalog(service.catalog());
    }

    @Override
    public Map<String, Object> dataPackage(String conjunto) {
        ExportDataset c = conjunto(conjunto);
        return service.catalog().stream().filter(x -> x.conjunto() == c).findFirst()
                .map(DataMapper::dataPackage).orElseThrow();
    }

    /**
     * O corpo vai direto do disco (Resource): o Spring responde 206 a Range e 304 a If-None-Match igual ao ETag.
     * Fica fora de CacheHttpFilter, que guardaria o arquivo inteiro em memória para calcular um ETag.
     */
    @Override
    public ResponseEntity<Resource> arquivo(String conjunto, String arquivo, String range, String unlessMatching,
                                            String client) {
        ExportDataset c = conjunto(conjunto);
        Matcher m = FILE.matcher(arquivo);
        if (!m.matches()) throw new ResourceNotFoundException("arquivo da base", conjunto + "/" + arquivo);
        int ano = Integer.parseInt(m.group(1));
        boolean newValue = unlessMatching == null && (range == null || range.strip().startsWith("bytes=0-"));
        OpenDatasetExportUsecase.DataFile a = service.open(new OpenDatasetExportUsecase.Input(c, ano, client, newValue, Dates.hoje()));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/gzip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("nexopublico-" + c.codigo() + "-" + ano + ".csv.gz").build().toString())
                .eTag(a.exportacao().sha256())
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(new FileSystemResource(a.caminho()));
    }

    private static ExportDataset conjunto(String codigo) {
        return ExportDataset.fromCode(codigo).orElseThrow(() -> new ResourceNotFoundException("conjunto da base", codigo));
    }
}
