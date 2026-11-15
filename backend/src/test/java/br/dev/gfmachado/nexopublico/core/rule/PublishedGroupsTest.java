package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PublishedGroupsTest {

    @Test
    void gruposPequenosVaoParaOutrosNoFim() {
        var c = new LinkedHashMap<String, Long>(Map.of("SP", 9L, "PE", 5L, "AC", 1L, "RR", 2L));
        assertThat(PublishedGroups.publicar(c, 5)).containsExactly(
                new PublishedGroups.Group("SP", 9), new PublishedGroups.Group("PE", 5), new PublishedGroups.Group(PublishedGroups.OUTROS, 3));
    }

    @Test
    void totalAbaixoDoMinimoNaoPublicaNada() {
        assertThat(PublishedGroups.publicar(Map.of("SP", 3L, "PE", 1L), 5)).isEmpty();
    }

    @Test
    void semGruposPequenosNaoHaOutros() {
        assertThat(PublishedGroups.publicar(Map.of("SP", 6L), 5)).containsExactly(new PublishedGroups.Group("SP", 6));
    }
}
