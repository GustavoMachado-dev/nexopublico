package br.dev.gfmachado.nexopublico.presentation.response;

import java.util.List;

public record PaginaResponse<T>(List<T> itens, int pagina, int itensPorPagina, long total, int totalPaginas) {}
