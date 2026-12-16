package br.dev.gfmachado.nexopublico.infrastructure.cache;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EdgeCachePropertiesTest {

    private static final String ZONE = "0123456789abcdef0123456789abcdef";

    @Test
    void purgeNeedsZoneAndToken() {
        assertThat(new EdgeCacheProperties(ZONE, "token").enabled()).isTrue();
        assertThat(new EdgeCacheProperties(ZONE, "").enabled()).isFalse();
        assertThat(new EdgeCacheProperties(ZONE, null).enabled()).isFalse();
        assertThat(new EdgeCacheProperties(null, "token").enabled()).isFalse();
        assertThat(new EdgeCacheProperties("", "token").enabled()).isFalse();
    }

    @Test
    void zoneMustBeAZoneIdBecauseItGoesIntoTheApiPath() {
        assertThat(new EdgeCacheProperties("../accounts", "token").enabled()).isFalse();
        assertThat(new EdgeCacheProperties(ZONE + "/x", "token").enabled()).isFalse();
        assertThat(new EdgeCacheProperties(ZONE.toUpperCase(), "token").enabled()).isFalse();
    }

    @Test
    void purgeWithoutConfigurationDoesNothing() {
        // No zone and no token: the call returns without trying the network.
        new CloudflareEdgeCache(new EdgeCacheProperties(null, null)).purge();
    }
}
