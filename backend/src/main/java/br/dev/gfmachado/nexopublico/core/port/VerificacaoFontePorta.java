package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.VerificacaoFonte;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Histórico das verificações da Câmara (controle.verificacao_fonte). */
public interface VerificacaoFontePorta {

    void registrar(VerificacaoFonte verificacao);

    /** As mais recentes do alvo, da mais nova para a mais antiga. */
    List<VerificacaoFonte> recentes(VerificacaoFonte.Alvo alvo, int limite);

    /** A última verificação bem-sucedida do alvo, mesmo fora da janela de {@link #recentes}. */
    Optional<VerificacaoFonte> ultimaOk(VerificacaoFonte.Alvo alvo);

    void apagarAntesDe(OffsetDateTime limite);
}
