package br.dev.gfmachado.nexopublico.infrastructure.cache;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * Cache em memória (ConcurrentMap) para leituras caras e estáveis entre cargas: referências, análises.
 * Os dados só mudam nas cargas, e SincronizacaoService limpa todos os caches ao final de cada uma.
 */
@Configuration
@EnableCaching
public class CacheConfig {}
