package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.DownloadBaseResultDTO;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.presentation.response.DataResponse;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Dataset catalog and data package (Frictionless Data Package v2, with the fields used here). */
public final class DataMapper {

    /** License of the published datasets (CC BY 4.0). */
    static final DataResponse.License LICENSE = new DataResponse.License(
        "CC-BY-4.0",
        "https://creativecommons.org/licenses/by/4.0/"
    );
    /** Origin of the data: the Chamber's open data portal. */
    static final String SOURCE = "https://dadosabertos.camara.leg.br";

    /** Static helpers only; the class is not instantiated. */
    private DataMapper() {}

    /** Public path of a dataset's compressed CSV for one year. */
    public static String path(String dataset, int year) {
        return "/api/dados/" + dataset + "/" + year + ".csv.gz";
    }

    /** Catalog of the downloadable datasets, with the license and the data source. */
    public static DataResponse.Catalog catalog(List<DownloadBaseResultDTO> datasets) {
        return new DataResponse.Catalog(
            LICENSE,
            SOURCE,
            datasets
                .stream()
                .map(DataMapper::dataset)
                .toList()
        );
    }

    /** Catalog entry of a dataset: dictionary, data package path and one file per year with its origins. */
    private static DataResponse.Dataset dataset(DownloadBaseResultDTO c) {
        String code = c.dataset().code();
        return new DataResponse.Dataset(
            code,
            c.dictionary().title(),
            c.dictionary().description(),
            c.dictionary().notes(),
            c.dictionary().fields()
                .stream()
                .map(
                    x -> new DataResponse.Field(
                        x.name(),
                        x.kind(),
                        x.description()
                    )
                )
                .toList(),
            "/api/dados/" + code + "/datapackage.json",
            c.files()
                .stream()
                .map(
                    a -> new DataResponse.DataFile(
                        a.year(),
                        path(
                            code,
                            a.year()
                        ),
                        a.rows(),
                        a.bytes(),
                        a.sha256(),
                        a.generatedAt(),
                        origins(
                            a,
                            c.origins()
                        )
                    )
                )
                .toList()
        );
    }

    /** Freshly generated DataFile (response of /admin), without the detailed origins. */
    public static DataResponse.DataFile generated(DatasetExport a) {
        return new DataResponse.DataFile(
            a.year(),
            path(
                a.dataset().code(),
                a.year()
            ),
            a.rows(),
            a.bytes(),
            a.sha256(),
            a.generatedAt(),
            List.of()
        );
    }

    /** Data loads that produced the file (by load id), in the order of the supplied list. */
    private static List<DataResponse.Origin> origins(DatasetExport a, List<ReferenceQueries.LatestDataLoad> everyOne) {
        return everyOne
            .stream()
            .filter(o -> a.loads().contains(o.loadId()))
            .map(
                o -> new DataResponse.Origin(
                    o.loadId(),
                    o.resource(),
                    o.reference(),
                    o.origin(),
                    o.sha256(),
                    o.completedAt()
                )
            )
            .toList();
    }

    /** Data package of a dataset: one resource per year, with a path relative to the datapackage.json itself. */
    public static Map<String, Object> dataPackage(DownloadBaseResultDTO c) {
        String code = c.dataset().code();
        /** Table schema built from the dictionary fields, shared by every yearly resource. */
        Map<String, Object> schema = Map.of(
            "fields", c.dictionary().fields()
                .stream()
                .map(
                    x -> Map.of(
                        "name", x.name(),
                        "type", x.kind(),
                        "description", x.description()
                    )
                )
                .toList()
        );
        /** Package metadata, in insertion order; the version is the latest generation time among the files. */
        Map<String, Object> dataPackage = new LinkedHashMap<>();
        dataPackage.put("$schema", "https://datapackage.org/profiles/2.0/datapackage.json");
        dataPackage.put("name", "nexopublico-" + code);
        dataPackage.put(
            "title",
            c.dictionary().title()
        );
        dataPackage.put(
            "description",
            c.dictionary().description() + " " + String.join(
                " ",
                c.dictionary().notes()
            )
        );
        dataPackage.put(
            "version",
            c.files()
                .stream()
                .map(DatasetExport::generatedAt)
                .max(Comparator.naturalOrder())
                .map(OffsetDateTime::toString)
                .orElse(null)
        );
        dataPackage.put(
            "licenses",
            List.of(
                Map.of(
                    "name", LICENSE.name(),
                    "path", LICENSE.url(),
                    "title", "Creative Commons Atribuição 4.0 Internacional"
                )
            )
        );
        dataPackage.put(
            "contributors",
            List.of(
                Map.of(
                    "title", "NexoPúblico",
                    "roles", List.of("publisher")
                ),
                Map.of(
                    "title", "Gustavo Machado",
                    "roles", List.of("maintainer")
                )
            )
        );
        dataPackage.put(
            "sources",
            List.of(
                Map.of(
                    "title", "Câmara dos Deputados — Dados Abertos",
                    "path", SOURCE
                )
            )
        );
        /** One resource per generated file: the yearly gzip-compressed CSV, with its hash and its source loads. */
        dataPackage.put(
            "resources",
            c.files()
                .stream()
                .map(
                    a -> {
                        Map<String, Object> r = new LinkedHashMap<>();
                        r.put(
                            "name",
                            code + "-" + a.year()
                        );
                        r.put("type", "table");
                        r.put(
                            "path",
                            a.year() + ".csv.gz"
                        );
                        r.put("format", "csv");
                        r.put("mediatype", "text/csv");
                        r.put("encoding", "utf-8");
                        r.put("compression", "gz");
                        r.put(
                            "bytes",
                            a.bytes()
                        );
                        r.put(
                            "hash",
                            "sha256:" + a.sha256()
                        );
                        /** Each source names the resource, its year when present, the load and its completion date. */
                        r.put(
                            "sources",
                            origins(
                                a,
                                c.origins()
                            )
                                .stream()
                                .map(
                                    o -> {
                                        Map<String, Object> s = new LinkedHashMap<>();
                                        s.put(
                                            "title",
                                            o.resource() + (o.year() != null ? " " + o.year() : "") + ", carga " + o.loadId()
                                                + (o.completedAt() != null ? " de " + o.completedAt().toLocalDate() : "")
                                        );
                                        /** The origin path and the hash are added only when known. */
                                        if (o.origin() != null) s.put(
                                            "path",
                                            o.origin()
                                        );
                                        if (o.sha256() != null) s.put(
                                            "hash",
                                            "sha256:" + o.sha256()
                                        );
                                        return s;
                                    }
                                )
                                .toList()
                        );
                        r.put(
                            "dialect",
                            Map.of(
                                "delimiter", ",",
                                "header", true
                            )
                        );
                        r.put("schema", schema);
                        return r;
                    }
                )
                .toList()
        );
        return dataPackage;
    }
}
