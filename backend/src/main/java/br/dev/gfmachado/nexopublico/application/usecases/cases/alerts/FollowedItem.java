package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.FollowTargetType;

import java.util.Locale;
import java.util.regex.Pattern;

/** Validated kind and target of a follow or unfollow request. */
record FollowedItem(
    FollowTargetType kind,
    String target
) {

    /** Format of a target: a positive id with up to 9 digits and no leading zero. */
    private static final Pattern TARGET_FORMAT = Pattern.compile("[1-9]\\d{0,8}");

    /**
     * Validates a follow or unfollow request. The Plenary takes no target and gets an empty one;
     * the other kinds need an id.
     *
     * @throws InvalidDataException (400) when the kind is unknown or the target is not a valid id
     */
    static FollowedItem from(String kind, String target) {
        FollowTargetType t = parseKind(kind);

        if (t == FollowTargetType.PLENARY) {
            return new FollowedItem(t, "");
        }

        String a = target == null ? "" : target.strip();
        
        if (!TARGET_FORMAT.matcher(a).matches()) {
            throw new InvalidDataException(
                "alvo",
                "Item inválido."
            );
        }

        return new FollowedItem(t, a);
    }

    /**
     * Matches the kind by its code, ignoring case and surrounding spaces.
     *
     * @throws InvalidDataException (400) when the kind is missing or unknown
     */
    private static FollowTargetType parseKind(String kind) {
        try {
            return FollowTargetType.fromCode(kind == null ? "" : kind.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException(
                "tipo",
                "Item inválido."
            );
        }
    }
}
