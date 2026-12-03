package br.dev.gfmachado.nexopublico.application.usecases.cases.visits;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.FileAccessPort;
import br.dev.gfmachado.nexopublico.core.rule.FileAccess;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Counts a file request reported by the site's server (preview image, sitemap, feed). A kind or
 * detail outside the accepted sets (see FileAccess) is ignored.
 */
@Component
public class RecordFileAccessUsecase implements Usecase<RecordFileAccessUsecase.Input, Boolean> {

    /**
     * Carries the day, the kind and the detail of the request reported by the site's server.
     *
     * @param userAgent used only to infer the platform; it is not stored
     */
    public record Input(
        LocalDate day,
        String kind,
        String detail,
        String userAgent
    ) {}

    private final FileAccessPort accesses;

    /** Uses the file access store to count the request. */
    public RecordFileAccessUsecase(FileAccessPort accesses) {
        this.accesses = accesses;
    }

    /**
     * Checks the kind before the detail and counts the accepted request.
     *
     * @return true if it was counted
     */
    @Override
    public Boolean execute(Input input) {
        if (!FileAccess.SITE_KINDS.contains(input.kind())) {
            return false;
        }

        return (
            FileAccess.detail(
                input.kind(),
                input.detail(),
                input.userAgent()
            )
            .map(detail -> {
                accesses.register(input.day(), input.kind(), detail);
                return true;
            })
            .orElse(false)
        );
    }
}
