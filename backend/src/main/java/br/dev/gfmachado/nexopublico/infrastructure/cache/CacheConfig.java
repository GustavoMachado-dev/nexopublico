package br.dev.gfmachado.nexopublico.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

/**
 * In-memory cache (Caffeine) for expensive reads that are stable between data loads: reference data, analyses.
 * The data only changes during data loads, and SynchronizationService clears every cache at the end of each one.
 *
 * Each cache has a maximum number of entries: some of the keys come from API parameters, and without a cap a
 * client that varies the parameters would make the cache grow until memory runs out. Above the cap, the
 * least-used entries are evicted. The 24 h expiry is a second safeguard, in case a data load does not clear it.
 * Only the caches listed here exist: a new name in @Cacheable fails on the first call.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    static final Duration VALIDITY = Duration.ofHours(24);

    /** Maximum entries per cache. The per-legislative-term analyses hold large objects (vote matrix). */
    static final Map<String, Integer> CAPS = Map.ofEntries(
            Map.entry("legislatura-atual", 1),
            Map.entry("situacao-dados", 1),
            Map.entry("referencias", 8),
            Map.entry("partidos", 8),
            Map.entry("matriz-votos", 3),
            Map.entry("mapa-proximidade", 4),
            Map.entry("sobreposicao-frentes", 100),
            Map.entry("gargalos", 200),
            Map.entry("outliers", 200),
            Map.entry("lancamentos-incomuns", 500),
            Map.entry("valores-categoria", 2),
            Map.entry("gastos-panorama", 500),
            Map.entry("distribuicao-deputados", 8),
            Map.entry("fornecedores", 500),
            Map.entry("indice", 1),
            Map.entry("indice-pagina", 200));

    @Bean
    CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setAllowNullValues(false);
        // An empty list turns off on-demand cache creation. It comes before the registration: setCacheNames
        // recreates the caches it names with the default configuration, without a cap.
        manager.setCacheNames(Set.of());
        CAPS.forEach((name, teto) -> manager.registerCustomCache(name,
                Caffeine.newBuilder().maximumSize(teto).expireAfterWrite(VALIDITY).build()));
        return manager;
    }
}
