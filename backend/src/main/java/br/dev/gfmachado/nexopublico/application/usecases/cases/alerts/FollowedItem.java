package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.FollowTargetType;

/** Kind e alvo validados de um pedido de seguir ou deixar de seguir. */
record FollowedItem(FollowTargetType tipo, String alvo) {

    static FollowedItem from(String tipo, String alvo) {
        FollowTargetType t;
        try {
            t = FollowTargetType.valueOf(tipo == null ? "" : tipo.strip().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException("tipo", "Item inválido.");
        }
        if (t == FollowTargetType.PLENARIO) return new FollowedItem(t, "");
        String a = alvo == null ? "" : alvo.strip();
        if (!a.matches("[1-9]\\d{0,8}")) throw new InvalidDataException("alvo", "Item inválido.");
        return new FollowedItem(t, a);
    }
}
