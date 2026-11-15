package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.SourceCheck;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Histórico das verificações da Câmara (controle.verificacao_fonte). */
public interface SourceCheckPort {

    void registrar(SourceCheck verificacao);

    /** As mais recentes do alvo, da mais nova para a mais antiga. */
    List<SourceCheck> recentes(SourceCheck.Target alvo, int limite);

    /** A última verificação bem-sucedida do alvo, mesmo fora da janela de {@link #recentes}. */
    Optional<SourceCheck> ultimaOk(SourceCheck.Target alvo);

    void apagarAntesDe(OffsetDateTime limite);
}
