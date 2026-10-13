package br.dev.gfmachado.nexopublico.core.model;

import java.util.List;

/**
 * Resultado do cálculo de comportamento nas votações de um período.
 *
 * @param deputados          Contagens de fidelidade e alinhamento por deputado (só Plenário).
 * @param placares           Placar de cada partido em cada votação nominal, com a orientação que recebeu.
 * @param votosPlenario      Votos considerados no Plenário (exceto "Artigo 17").
 * @param votosComBancada    Desses, quantos tiveram a bancada do partido identificada.
 */
public record ComportamentoVotos(
        List<Deputado> deputados,
        List<PlacarPartido> placares,
        int votosPlenario,
        int votosComBancada
) {

    /** Contagens, não percentuais: somar períodos continua correto. */
    public record Deputado(int deputadoId, int comOrientacaoPartido, int fieisAoPartido,
                           int comOrientacaoGoverno, int alinhadosAoGoverno) {}

    /** @param orientacao Orientação recebida pelo partido (própria, da federação ou do bloco); pode ser null. */
    public record PlacarPartido(int votacaoId, int partidoId, int sim, int nao, int abstencao, int obstrucao,
                                String orientacao) {}
}
