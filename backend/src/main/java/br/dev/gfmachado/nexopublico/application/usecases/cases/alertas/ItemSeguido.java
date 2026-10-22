package br.dev.gfmachado.nexopublico.application.usecases.cases.alertas;

import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.TipoSeguimento;

/** Tipo e alvo validados de um pedido de seguir ou deixar de seguir. */
record ItemSeguido(TipoSeguimento tipo, String alvo) {

    static ItemSeguido de(String tipo, String alvo) {
        TipoSeguimento t;
        try {
            t = TipoSeguimento.valueOf(tipo == null ? "" : tipo.strip().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new DadoInvalidoException("tipo", "Item inválido.");
        }
        if (t == TipoSeguimento.PLENARIO) return new ItemSeguido(t, "");
        String a = alvo == null ? "" : alvo.strip();
        if (!a.matches("[1-9]\\d{0,8}")) throw new DadoInvalidoException("alvo", "Item inválido.");
        return new ItemSeguido(t, a);
    }
}
