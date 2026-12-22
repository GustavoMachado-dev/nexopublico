package br.dev.gfmachado.nexopublico.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

/**
 * Configures in-memory caches for reference data, expensive analyses and the most visited public queries.
 * SynchronizationService clears the caches after each data load.
 *
 * Per-cache entry limits bound growth from keys derived from API parameters.
 * Write-based expiration provides a fallback if invalidation is missed.
 */
@Configuration
@EnableCaching
@EnableConfigurationProperties(EdgeCacheProperties.class)
public class CacheConfig {

    static final Duration VALIDITY = Duration.ofHours(24);

    /** Maximum entries per cache. Some analyses store large values such as vote matrices. */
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
            Map.entry("indice-pagina", 200),
            Map.entry("deputados-lista", 200),
            Map.entry("deputado-perfil", 1000),
            Map.entry("deputado-gastos", 1000),
            Map.entry("deputado-votos", 1000),
            Map.entry("deputado-autorias", 1000),
            Map.entry("deputado-atuacao", 1000),
            Map.entry("deputado-trajetoria", 1000),
            Map.entry("votacoes-lista", 300),
            Map.entry("votacao", 500),
            Map.entry("proposicoes-lista", 300),
            Map.entry("partido", 100));

    @Bean
    CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setAllowNullValues(false);

        // Enter static mode with an empty registry before adding the custom caches.
        manager.setCacheNames(Set.of());
        CAPS.forEach((name, maximumEntries) ->
                manager.registerCustomCache(name, createCaffeineCache(maximumEntries))
        );

        return manager;
    }

    /** Hit and miss counts (recordStats) become the cache.gets metric, read by the dashboard's hit rate panel. */
    private static Cache<Object, Object> createCaffeineCache(int maximumEntries) {
        return Caffeine.newBuilder()
                .maximumSize(maximumEntries)
                .expireAfterWrite(VALIDITY)
                .recordStats()
                .build();
    }
}
