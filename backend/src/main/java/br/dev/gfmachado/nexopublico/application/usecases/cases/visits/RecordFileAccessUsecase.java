package br.dev.gfmachado.nexopublico.application.usecases.cases.visits;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.FileAccessPort;
import br.dev.gfmachado.nexopublico.core.rule.FileAccess;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Conta uma requisição de arquivo informada pelo servidor do site (imagem de prévia, sitemap, feed). Kind ou
 * detalhe fora dos conjuntos aceitos (ver FileAccess) é ignorado.
 *
 * @return true se contou.
 */
@Component
public class RecordFileAccessUsecase implements Usecase<RecordFileAccessUsecase.Input, Boolean> {

    /** @param userAgent Usado só para deduzir a plataforma; não é gravado. */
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
