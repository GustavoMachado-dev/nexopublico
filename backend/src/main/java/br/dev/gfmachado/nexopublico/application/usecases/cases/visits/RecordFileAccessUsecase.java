package br.dev.gfmachado.nexopublico.application.usecases.cases.visits;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.FileAccessPort;
import br.dev.gfmachado.nexopublico.core.rule.FileAccess;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Counts a file request reported by the site's server (preview image, sitemap, feed). A kind or
 * detail outside the accepted sets (see FileAccess) is ignored.
 *
 * @return true if it was counted.
 */
@Component
public class RecordFileAccessUsecase implements Usecase<RecordFileAccessUsecase.Input, Boolean> {

    /** @param userAgent Used only to infer the platform; it is not stored. */
    public record Input(LocalDate day, String kind, String detail, String userAgent) {}

    private final FileAccessPort accesses;

    public RecordFileAccessUsecase(FileAccessPort accesses) {
        this.accesses = accesses;
    }

    @Override
    public Boolean execute(Input input) {
        if (!FileAccess.SITE_KINDS.contains(input.kind())) return false;
        return FileAccess.detail(input.kind(), input.detail(), input.userAgent())
                .map(detail -> {
                    accesses.register(input.day(), input.kind(), detail);
                    return true;
                })
                .orElse(false);
    }
}
