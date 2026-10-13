package br.dev.gfmachado.nexopublico.core.model.consulta;

import java.time.LocalDate;
import java.util.List;

/** Modelos de consulta de partidos numa legislatura. */
public final class PartidosConsulta {

    private PartidosConsulta() {}

    /**
     * @param bancada             Deputados em exercício cujo registro mais recente é no partido.
     * @param coesaoMedia         Média do índice de Rice nas votações nominais do Plenário (0 a 1).
     * @param votacoesComparadas  Votações em que partido e Governo orientaram Sim ou Não.
     * @param alinhadasGoverno    Dessas, em quantas a orientação foi igual.
     * @param gastoTotal          Gasto da cota dos deputados enquanto no partido (centavos).
     * @param deputadosComGasto   Deputados com gasto pelo partido na legislatura.
     */
    public record Listagem(int id, String sigla, String nome, int bancada, Double coesaoMedia,
                           int votacoesComparadas, int alinhadasGoverno, long gastoTotal, int deputadosComGasto) {}

    public record Membro(int deputadoId, String nome, String uf, String situacao) {}

    public record Migracao(int deputadoId, String nome, String outroPartido, LocalDate data) {}

    public record BancadaMes(LocalDate mes, int deputados) {}

    public record Detalhe(Listagem resumo, Integer numeroEleitoral, String urlLogo, int legislatura,
                          List<Membro> membros, List<Migracao> entradas, List<Migracao> saidas,
                          List<BancadaMes> bancadaNoTempo) {}
}
