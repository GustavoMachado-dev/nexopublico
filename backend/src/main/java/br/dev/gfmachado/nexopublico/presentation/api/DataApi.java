package br.dev.gfmachado.nexopublico.presentation.api;

import br.dev.gfmachado.nexopublico.infrastructure.security.RateLimitFilter;
import br.dev.gfmachado.nexopublico.presentation.response.DataResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.Map;

@Tag(name = "Base para download",
        description = "Conjuntos completos em CSV comprimido (gzip), um arquivo por ano, com dicionário de dados. "
                + "Dados públicos da Câmara dos Deputados; organização e dicionário do NexoPúblico sob CC BY 4.0.")
/** Downloadable data endpoints: catalog, data package (Frictionless) and the dataset files. */
@RequestMapping("/api/dados")
public interface DataApi {

    @Operation(summary = "Catálogo",
            description = "Conjuntos, colunas, arquivos por ano (linhas, bytes, SHA-256) e as cargas da Câmara de origem.")
    @GetMapping
    DataResponse.Catalog catalog();

    @Operation(summary = "Pacote de dados (Frictionless Data Package)",
            description = "Descrição legível por máquina de um conjunto: arquivos, esquema das colunas, fontes e licença.")
    @GetMapping("/{conjunto}/datapackage.json")
    Map<String, Object> dataPackage(@PathVariable("conjunto") String dataset);

    @Operation(summary = "Arquivo de um ano",
            description = "CSV UTF-8 com cabeçalho, separador vírgula, comprimido com gzip. Aceita Range (continuar um "
                    + "download) e If-None-Match (o ETag é o SHA-256). Cota: 30 downloads novos por IP por hora (429).")
    @GetMapping("/{conjunto}/{arquivo}")
    ResponseEntity<Resource> file(@PathVariable("conjunto") String dataset, @PathVariable("arquivo") String file,
                                     @Parameter(hidden = true) @RequestHeader(name = "Range", required = false) String range,
                                     @Parameter(hidden = true) @RequestHeader(name = "If-None-Match", required = false) String unlessMatching,
                                     @Parameter(hidden = true) @RequestAttribute(name = RateLimitFilter.CLIENT_ATTRIBUTE, required = false)
                                     String client);
}
