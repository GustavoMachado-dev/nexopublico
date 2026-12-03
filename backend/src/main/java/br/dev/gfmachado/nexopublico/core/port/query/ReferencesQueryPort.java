package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;

import java.util.List;

/** Read port of the references: filter values, global search, data load status and the current term. */
public interface ReferencesQueryPort {

    /** Values for the filters; parties and legislative bodies are those with activity in the legislative term. */
    ReferenceQueries.References references(int term);

    /** Up to {@code limit} results per kind. */
    ReferenceQueries.GlobalSearch search(String text, int limit);

    ReferenceQueries.DataStatus dataStatus();

    /** Last update, rejections and warnings of the file data loads. */
    ReferenceQueries.DataLoadsStatus loadsStatus();

    List<ReferenceQueries.DataLoad> recentLoads(int limit);

    /** Most recent legislative term on record. */
    int currentTerm();
}
