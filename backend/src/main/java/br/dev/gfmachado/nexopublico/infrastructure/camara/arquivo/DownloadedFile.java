package br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo;

import java.nio.file.Path;

/** DataFile baixado e guardado localmente (fora do banco), com o SHA-256 do conteúdo. */
public record DownloadedFile(String url, Path caminho, byte[] sha256) {}
