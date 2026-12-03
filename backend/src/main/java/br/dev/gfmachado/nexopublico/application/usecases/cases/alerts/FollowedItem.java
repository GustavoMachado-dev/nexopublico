package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.FollowTargetType;

/** Validated kind and target of a follow or unfollow request. */
record FollowedItem(
    FollowTargetType kind,
    String target
) {

    static FollowedItem from(String kind, String target) {
        FollowTargetType t;
        try {
            t = FollowTargetType.fromCode(kind == null ? "" : kind.strip().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException(
                "tipo",
                "Item inválido."
            );
        }
        if (t == FollowTargetType.PLENARY) return new FollowedItem(t, "");
        String a = target == null ? "" : target.strip();
        if (!a.matches("[1-9]\\d{0,8}")) throw new InvalidDataException("alvo", "Item inválido.");
        return new FollowedItem(t, a);
    }
}
