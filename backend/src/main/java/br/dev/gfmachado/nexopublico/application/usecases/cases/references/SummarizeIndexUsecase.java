package br.dev.gfmachado.nexopublico.application.usecases.cases.references;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.query.IndexQueries;
import br.dev.gfmachado.nexopublico.core.port.query.IndexQueryPort;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/** Total and update date of each kind in the index: the sitemap splits each kind into pages based on this. */
@Component
public class SummarizeIndexUsecase implements Usecase<Void, List<IndexQueries.Kind>> {

    private final IndexQueryPort port;

    /** Uses the index queries to read each kind. */
    public SummarizeIndexUsecase(IndexQueryPort port) {
        this.port = port;
    }

    /** Reads the summary of every kind, in the order of IndexKind. */
    @Override
    public List<IndexQueries.Kind> execute(Void entry) {
        return (
            Arrays.stream(IndexKind.values())
            .map(port::kind)
            .toList()
        );
    }
}
