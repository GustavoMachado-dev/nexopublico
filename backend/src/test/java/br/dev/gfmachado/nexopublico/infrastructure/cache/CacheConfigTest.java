package br.dev.gfmachado.nexopublico.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;

import static org.assertj.core.api.Assertions.assertThat;

class CacheConfigTest {

    private final CacheManager manager = new CacheConfig().cacheManager();

    @Test
    void eachCacheHasConfiguredCap() {
        CacheConfig.CAPS.forEach((nome, teto) -> {
            Cache<Object, Object> isNative = ((CaffeineCache) manager.getCache(nome)).getNativeCache();
            assertThat(isNative.policy().eviction().orElseThrow().getMaximum()).as(nome).isEqualTo(teto.longValue());
            assertThat(isNative.policy().expireAfterWrite().orElseThrow().getExpiresAfter()).as(nome).isEqualTo(CacheConfig.VALIDITY);
        });
    }

    @Test
    void unregisteredNameDoesNotCreateCache() {
        assertThat(manager.getCache("inventado")).isNull();
    }

    @Test
    void aboveCapEntriesAreEvicted() {
        Cache<Object, Object> isNative = ((CaffeineCache) manager.getCache("gargalos")).getNativeCache();
        for (int i = 0; i < 5_000; i++) isNative.put(i, i);
        isNative.cleanUp();
        assertThat(isNative.estimatedSize()).isLessThanOrEqualTo(CacheConfig.CAPS.get("gargalos"));
    }
}
