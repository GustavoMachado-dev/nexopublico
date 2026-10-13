package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.ComportamentoVotos;
import br.dev.gfmachado.nexopublico.core.model.OrientacaoBancada;
import br.dev.gfmachado.nexopublico.core.model.VotoNominal;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalculoComportamentoTest {

    @Test
    void fidelidadeAlinhamentoEPlacar() {
        List<OrientacaoBancada> orientacoes = List.of(
                new OrientacaoBancada(1, "Fdr PT-PCdoB-PV", "Sim"),
                new OrientacaoBancada(1, "Governo", "Sim"),
                new OrientacaoBancada(2, "Fdr PT-PCdoB-PV", "Liberado"),
                new OrientacaoBancada(2, "Governo", "Não"));
        List<VotoNominal> votos = List.of(
                new VotoNominal(1, 10, 7, "PT", "Sim", true),
                new VotoNominal(1, 11, 7, "PT", "Não", true),
                new VotoNominal(1, 12, 8, "PDT", "Sim", true),        // bancada não identificada
                new VotoNominal(1, 13, 9, "PL", "Artigo 17", true),   // ignorado
                new VotoNominal(2, 10, 7, "PT", "Sim", true),         // Liberado: não conta na fidelidade
                new VotoNominal(3, 10, 7, "PT", "Sim", false));       // comissão: só placar

        ComportamentoVotos r = CalculoComportamento.calcular(votos, orientacoes);

        assertThat(r.votosPlenario()).isEqualTo(4);
        assertThat(r.votosComBancada()).isEqualTo(3);
        assertThat(r.deputados()).contains(
                new ComportamentoVotos.Deputado(10, 1, 1, 2, 1),
                new ComportamentoVotos.Deputado(11, 1, 0, 1, 0),
                new ComportamentoVotos.Deputado(12, 0, 0, 1, 1));
        assertThat(r.placares()).contains(
                new ComportamentoVotos.PlacarPartido(1, 7, 1, 1, 0, 0, "Sim"),
                new ComportamentoVotos.PlacarPartido(2, 7, 1, 0, 0, 0, "Liberado"),
                new ComportamentoVotos.PlacarPartido(3, 7, 1, 0, 0, 0, null));
    }
}
