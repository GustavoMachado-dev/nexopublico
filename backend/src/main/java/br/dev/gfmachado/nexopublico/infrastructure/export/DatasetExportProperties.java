package br.dev.gfmachado.nexopublico.infrastructure.export;

import org.springframework.boot.context.properties.bind.Name;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * Downloadable database (prefix "nexopublico.exportacao").
 *
 * @param directory Where the published files live, outside the database. Must persist across restarts.
 */
@ConfigurationProperties("nexopublico.exportacao")
public record DatasetExportProperties(@Name("diretorio") Path directory) {}
