package br.dev.gfmachado.nexopublico.core.model.consulta;

import br.dev.gfmachado.nexopublico.core.model.Legislatura;

import java.time.OffsetDateTime;
import java.util.List;

/** Listas para filtros, busca global e situação dos dados. */
public final class ReferenciasConsulta {

    private ReferenciasConsulta() {}

    /** Valores válidos para os filtros da aplicação. */
    public record Referencias(List<Legislatura> legislaturas, List<Refs.Item> ufs, List<Refs.Item> partidos,
                              List<Refs.Item> temas, List<Refs.Item> categoriasDespesa,
                              List<Refs.Item> tiposProposicao, List<Refs.Item> situacoesProposicao,
                              List<Refs.Item> tiposEvento, List<Refs.Item> orgaos) {}

    public record BuscaGlobal(List<Refs.Item> deputados, List<Refs.Item> proposicoes, List<Refs.Item> partidos,
                              List<Refs.Item> orgaos, List<Refs.Item> frentes, List<Refs.Item> fornecedores) {}

    public record UltimaCarga(String recurso, Integer referencia, OffsetDateTime concluidaEm, Integer linhas) {}

    public record Totais(long deputados, long proposicoes, long votacoes, long votos, long despesas, long eventos) {}

    public record SituacaoDados(List<UltimaCarga> cargas, Totais totais) {}

    public record Carga(int id, String fonte, String recurso, String origem, String status,
                        OffsetDateTime iniciadaEm, OffsetDateTime concluidaEm, Integer linhasLidas,
                        Integer linhasGravadas, String erro) {}
}
