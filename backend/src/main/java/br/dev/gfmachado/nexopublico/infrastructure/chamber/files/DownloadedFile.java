package br.dev.gfmachado.nexopublico.infrastructure.chamber.files;

import java.nio.file.Path;

/** Data file downloaded and stored locally (outside the database), with the SHA-256 of its content. */
public record DownloadedFile(String url, Path path, byte[] sha256) {}
