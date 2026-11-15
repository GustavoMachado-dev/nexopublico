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

/** Catálogo da base e pacote de dados (Frictionless Data Package v2, com os campos usados aqui). */
public final class DataMapper {

    static final DataResponse.License LICENCA =
            new DataResponse.License("CC-BY-4.0", "https://creativecommons.org/licenses/by/4.0/");
    static final String SOURCE = "https://dadosabertos.camara.leg.br";

    private DataMapper() {}

    public static String caminho(String conjunto, int ano) {
        return "/api/dados/" + conjunto + "/" + ano + ".csv.gz";
    }

    public static DataResponse.Catalog catalog(List<DownloadBaseResultDTO> conjuntos) {
        return new DataResponse.Catalog(LICENCA, SOURCE, conjuntos.stream().map(DataMapper::conjunto).toList());
    }

    private static DataResponse.Dataset conjunto(DownloadBaseResultDTO c) {
        String codigo = c.conjunto().codigo();
        return new DataResponse.Dataset(codigo, c.dicionario().titulo(), c.dicionario().descricao(),
                c.dicionario().observacoes(),
                c.dicionario().campos().stream().map(x -> new DataResponse.Field(x.nome(), x.tipo(), x.descricao())).toList(),
                "/api/dados/" + codigo + "/datapackage.json",
                c.arquivos().stream().map(a -> new DataResponse.DataFile(a.ano(), caminho(codigo, a.ano()), a.linhas(), a.bytes(),
                        a.sha256(), a.geradaEm(), origens(a, c.origens()))).toList());
    }

    /** DataFile recém-gerado (resposta de /admin), sem as origens detalhadas. */
    public static DataResponse.DataFile generated(DatasetExport a) {
        return new DataResponse.DataFile(a.ano(), caminho(a.conjunto().codigo(), a.ano()), a.linhas(), a.bytes(), a.sha256(),
                a.geradaEm(), List.of());
    }

    private static List<DataResponse.Origin> origens(DatasetExport a, List<ReferenceQueries.LatestDataLoad> todas) {
        return todas.stream().filter(o -> a.cargas().contains(o.cargaId()))
                .map(o -> new DataResponse.Origin(o.cargaId(), o.recurso(), o.referencia(), o.origem(), o.sha256(), o.concluidaEm()))
                .toList();
    }

    /** Pacote de dados de um conjunto: um recurso por ano, com caminho relativo ao próprio datapackage.json. */
    public static Map<String, Object> dataPackage(DownloadBaseResultDTO c) {
        String codigo = c.conjunto().codigo();
        Map<String, Object> schema = Map.of("fields", c.dicionario().campos().stream()
                .map(x -> Map.of("name", x.nome(), "type", x.tipo(), "description", x.descricao())).toList());
        Map<String, Object> dataPackage = new LinkedHashMap<>();
        dataPackage.put("$schema", "https://datapackage.org/profiles/2.0/datapackage.json");
        dataPackage.put("name", "nexopublico-" + codigo);
        dataPackage.put("title", c.dicionario().titulo());
        dataPackage.put("description", c.dicionario().descricao() + " " + String.join(" ", c.dicionario().observacoes()));
        dataPackage.put("version", c.arquivos().stream().map(DatasetExport::geradaEm).max(Comparator.naturalOrder())
                .map(OffsetDateTime::toString).orElse(null));
        dataPackage.put("licenses", List.of(Map.of("name", LICENCA.nome(), "path", LICENCA.url(),
                "title", "Creative Commons Atribuição 4.0 Internacional")));
        dataPackage.put("contributors", List.of(Map.of("title", "NexoPúblico", "roles", List.of("publisher")),
                Map.of("title", "Gustavo Machado", "roles", List.of("maintainer"))));
        dataPackage.put("sources", List.of(Map.of("title", "Câmara dos Deputados — Dados Abertos", "path", SOURCE)));
        dataPackage.put("resources", c.arquivos().stream().map(a -> {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("name", codigo + "-" + a.ano());
            r.put("type", "table");
            r.put("path", a.ano() + ".csv.gz");
            r.put("format", "csv");
            r.put("mediatype", "text/csv");
            r.put("encoding", "utf-8");
            r.put("compression", "gz");
            r.put("bytes", a.bytes());
            r.put("hash", "sha256:" + a.sha256());
            r.put("sources", origens(a, c.origens()).stream()
                    .map(o -> {
                        Map<String, Object> s = new LinkedHashMap<>();
                        s.put("title", o.recurso() + (o.ano() != null ? " " + o.ano() : "") + ", carga " + o.cargaId()
                                + (o.concluidaEm() != null ? " de " + o.concluidaEm().toLocalDate() : ""));
                        if (o.origem() != null) s.put("path", o.origem());
                        if (o.sha256() != null) s.put("hash", "sha256:" + o.sha256());
                        return s;
                    }).toList());
            r.put("dialect", Map.of("delimiter", ",", "header", true));
            r.put("schema", schema);
            return r;
        }).toList());
        return dataPackage;
    }
}
