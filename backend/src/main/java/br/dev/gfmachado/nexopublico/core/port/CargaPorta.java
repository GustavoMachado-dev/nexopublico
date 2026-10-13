package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.NovaCarga;

import java.util.Optional;

/**
 * Registro das cargas (controle.carga). Cada operação é gravada na sua própria transação, para que
 * uma falha na carga ainda deixe registrado que ela falhou.
 */
public interface CargaPorta {

    int iniciar(NovaCarga carga);

    void concluir(int cargaId, int linhasLidas, int linhasGravadas);

    void falhar(int cargaId, String erro);

    /** Hash do arquivo da última carga concluída do recurso a partir da mesma origem (URL), se houver. */
    Optional<byte[]> hashUltimaConcluida(String recurso, String origem);
}
