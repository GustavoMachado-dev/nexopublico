package br.dev.gfmachado.nexopublico.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;

import static org.assertj.core.api.Assertions.assertThat;

class CacheConfigTest {

    private final CacheManager manager = new CacheConfig().cacheManager();

    @Test
    void cadaCacheTemOTetoConfigurado() {
        CacheConfig.TETOS.forEach((nome, teto) -> {
            Cache<Object, Object> nativo = ((CaffeineCache) manager.getCache(nome)).getNativeCache();
            assertThat(nativo.policy().eviction().orElseThrow().getMaximum()).as(nome).isEqualTo(teto.longValue());
            assertThat(nativo.policy().expireAfterWrite().orElseThrow().getExpiresAfter()).as(nome).isEqualTo(CacheConfig.VALIDADE);
        });
    }

    @Test
    void nomeNaoRegistradoNaoCriaCache() {
        assertThat(manager.getCache("inventado")).isNull();
    }

    @Test
    void acimaDoTetoAsEntradasSaem() {
        Cache<Object, Object> nativo = ((CaffeineCache) manager.getCache("gargalos")).getNativeCache();
        for (int i = 0; i < 5_000; i++) nativo.put(i, i);
        nativo.cleanUp();
        assertThat(nativo.estimatedSize()).isLessThanOrEqualTo(CacheConfig.TETOS.get("gargalos"));
    }
}
