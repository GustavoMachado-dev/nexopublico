package br.dev.gfmachado.nexopublico.infrastructure.chamber.files;

import org.springframework.boot.context.properties.bind.Name;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

import java.nio.file.Path;
import java.time.Duration;

/**
 * Configuration of the annual bulk files (prefix "nexopublico.arquivos").
 *
 * @param rawDirectory   Where to store the downloaded files, outside the database, for reprocessing.
 * @param urlBase        Root of the Chamber's bulk files.
 * @param urlCota        URL template of the annual allowance (CEAP) file; "{ano}" is replaced.
 * @param timeout        Maximum duration of each download.
 * @param maxSize        Maximum size of a file; above it the download is aborted. The largest
 *                       Chamber files measured (2018 to 2026) are below 500 MB.
 */
@ConfigurationProperties("nexopublico.arquivos")
public record FileProperties(
        @Name("diretorioBruto") Path rawDirectory,
        @DefaultValue("https://dadosabertos.camara.leg.br/arquivos") String urlBase,
        @DefaultValue("https://www.camara.leg.br/cotas/Ano-{ano}.csv.zip") String urlCota,
        @DefaultValue("10m") Duration timeout,
        @DefaultValue("1GB") DataSize maxSize
) {}
