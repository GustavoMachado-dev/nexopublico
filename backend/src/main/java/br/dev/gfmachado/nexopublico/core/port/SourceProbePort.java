package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.SourceCheck;

/** Lightweight call to the Chamber to check it responds in the expected format. Never throws: failure is a result. */
public interface SourceProbePort {

    SourceCheck runProbe(SourceCheck.Target target);
}
