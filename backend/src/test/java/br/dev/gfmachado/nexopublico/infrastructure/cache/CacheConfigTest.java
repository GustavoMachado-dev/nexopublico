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
        CacheConfig.CAPS.forEach((name, cap) -> {
            Cache<Object, Object> nativeCache = ((CaffeineCache) manager.getCache(name)).getNativeCache();
            assertThat(nativeCache.policy().eviction().orElseThrow().getMaximum()).as(name).isEqualTo(cap.longValue());
            assertThat(nativeCache.policy().expireAfterWrite().orElseThrow().getExpiresAfter()).as(name).isEqualTo(CacheConfig.VALIDITY);
        });
    }

    @Test
    void eachCacheRecordsHitsAndMisses() {
        CacheConfig.CAPS.keySet().forEach(name -> {
            Cache<Object, Object> nativeCache = ((CaffeineCache) manager.getCache(name)).getNativeCache();
            nativeCache.getIfPresent("ausente");
            nativeCache.put("presente", 1);
            nativeCache.getIfPresent("presente");
            assertThat(nativeCache.stats().missCount()).as(name).isEqualTo(1);
            assertThat(nativeCache.stats().hitCount()).as(name).isEqualTo(1);
        });
    }

    @Test
    void unregisteredNameDoesNotCreateCache() {
        assertThat(manager.getCache("inventado")).isNull();
    }

    @Test
    void aboveCapEntriesAreEvicted() {
        Cache<Object, Object> nativeCache = ((CaffeineCache) manager.getCache("gargalos")).getNativeCache();
        for (int i = 0; i < 5_000; i++) nativeCache.put(i, i);
        nativeCache.cleanUp();
        assertThat(nativeCache.estimatedSize()).isLessThanOrEqualTo(CacheConfig.CAPS.get("gargalos"));
    }
}
