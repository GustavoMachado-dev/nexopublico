package br.dev.gfmachado.nexopublico.core.model;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Datasets of the downloadable database, one file per year. The code is the one used in the URL and the file name;
 * each dataset's query and dictionary live in resources/exportacao/{code}.sql and .json.
 *
 * @param resources {@code controle.carga} resources the data comes from (to record the source data loads).
 */
public enum ExportDataset {
    METRICAS_DEPUTADOS("metricas-deputados", List.of("despesas", "votacoes", "votacoes_votos", "votacoes_orientacoes",
            "eventos_presenca", "proposicoes_autores", "deputados", "deputados_historico")),
    DESPESAS("despesas", List.of("despesas", "deputados")),
    VOTACOES("votacoes", List.of("votacoes", "votacoes_objetos", "votacoes_proposicoes")),
    VOTOS("votos", List.of("votacoes_votos", "votacoes_orientacoes", "deputados")),
    ORIENTACOES("orientacoes", List.of("votacoes_orientacoes")),
    PROPOSICOES("proposicoes", List.of("proposicoes", "proposicoes_temas", "proposicoes_autores"));

    private final String code;
    private final List<String> resources;

    ExportDataset(String code, List<String> resources) {
        this.code = code;
        this.resources = resources;
    }

    public String code() {
        return code;
    }

    public List<String> resources() {
        return resources;
    }

    public static Optional<ExportDataset> fromCode(String code) {
        return Arrays.stream(values()).filter(c -> c.code.equals(code)).findFirst();
    }
}
