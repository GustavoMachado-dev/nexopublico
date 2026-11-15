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
 * Cache em memória (Caffeine) para leituras caras e estáveis entre cargas: referências, análises.
 * Os dados só mudam nas cargas, e SynchronizationService limpa todos os caches ao final de cada uma.
 *
 * Cada cache tem um número máximo de entradas: parte das chaves vem de parâmetros da API, e sem teto um
 * cliente que varie os parâmetros faria o cache crescer até esgotar a memória. Acima do teto, saem as
 * entradas menos usadas. A validade de 24 h é uma segunda garantia, para o caso de uma carga não limpar.
 * Só existem os caches listados aqui: um nome novo em @Cacheable falha na primeira chamada.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    static final Duration VALIDADE = Duration.ofHours(24);

    /** Entradas máximas por cache. As análises por legislatura guardam objetos grandes (matriz de votos). */
    static final Map<String, Integer> TETOS = Map.ofEntries(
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
        // Lista vazia desliga a criação de caches sob demanda. Vem antes do registro: setCacheNames recria os
        // caches que nomeia com a configuração padrão, sem teto.
        manager.setCacheNames(Set.of());
        TETOS.forEach((nome, teto) -> manager.registerCustomCache(nome,
                Caffeine.newBuilder().maximumSize(teto).expireAfterWrite(VALIDADE).build()));
        return manager;
    }
}
