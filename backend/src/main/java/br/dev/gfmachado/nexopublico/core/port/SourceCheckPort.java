package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.SourceCheck;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** History of checks against the Chamber ({@code controle.verificacao_fonte}). */
public interface SourceCheckPort {

    void register(SourceCheck verification);

    /** The most recent checks of the target, newest first. */
    List<SourceCheck> recent(SourceCheck.Target target, int limit);

    /** The last successful check of the target, even outside the {@link #recent} window. */
    Optional<SourceCheck> lastOk(SourceCheck.Target target);

    void deleteBefore(OffsetDateTime limit);
}
