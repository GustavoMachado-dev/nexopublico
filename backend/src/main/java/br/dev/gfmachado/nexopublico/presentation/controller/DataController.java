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
    public Map<String, Object> dataPackage(String dataset) {
        ExportDataset c = dataset(dataset);
        return service.catalog().stream().filter(x -> x.dataset() == c).findFirst()
                .map(DataMapper::dataPackage).orElseThrow();
    }

    /**
     * The body goes straight from disk (Resource): Spring answers 206 to Range and 304 to an If-None-Match equal to
     * the ETag. It stays outside CacheHttpFilter, which would keep the whole file in memory to compute an ETag.
     */
    @Override
    public ResponseEntity<Resource> file(String dataset, String file, String range, String unlessMatching,
                                            String client) {
        ExportDataset c = dataset(dataset);
        Matcher m = FILE.matcher(file);
        if (!m.matches()) throw new ResourceNotFoundException("arquivo da base", dataset + "/" + file);
        int year = Integer.parseInt(m.group(1));
        boolean newValue = unlessMatching == null && (range == null || range.strip().startsWith("bytes=0-"));
        OpenDatasetExportUsecase.DataFile a = service.open(new OpenDatasetExportUsecase.Input(c, year, client, newValue, Dates.today()));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/gzip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("nexopublico-" + c.code() + "-" + year + ".csv.gz").build().toString())
                .eTag(a.export().sha256())
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(new FileSystemResource(a.path()));
    }

    private static ExportDataset dataset(String code) {
        return ExportDataset.fromCode(code).orElseThrow(() -> new ResourceNotFoundException("conjunto da base", code));
    }
}
