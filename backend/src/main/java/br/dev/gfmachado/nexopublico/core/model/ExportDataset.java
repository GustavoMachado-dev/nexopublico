package br.dev.gfmachado.nexopublico.core.model;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * SortedIdSets da base para download, um arquivo por ano. O código é o da URL e do nome do arquivo; a consulta e o
 * dicionário de cada um ficam em resources/exportacao/{codigo}.sql e .json.
 *
 * @param resources Recursos de controle.carga de que os dados vêm (para registrar as cargas de origem).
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
