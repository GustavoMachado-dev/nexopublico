package br.dev.gfmachado.nexopublico.infrastructure.export;

import org.springframework.boot.context.properties.bind.Name;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * Base para download (prefixo "nexopublico.exportacao").
 *
 * @param directory Onde ficam os arquivos publicados, fora do banco. Deve persistir entre reinícios.
 */
@ConfigurationProperties("nexopublico.exportacao")
public record DatasetExportProperties(@Name("diretorio") Path directory) {}
