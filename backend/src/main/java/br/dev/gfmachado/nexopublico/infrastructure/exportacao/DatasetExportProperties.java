package br.dev.gfmachado.nexopublico.infrastructure.exportacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * Base para download (prefixo "nexopublico.exportacao").
 *
 * @param diretorio Onde ficam os arquivos publicados, fora do banco. Deve persistir entre reinícios.
 */
@ConfigurationProperties("nexopublico.exportacao")
public record DatasetExportProperties(Path diretorio) {}
