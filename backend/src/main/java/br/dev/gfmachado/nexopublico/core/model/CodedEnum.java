package br.dev.gfmachado.nexopublico.core.model;

/**
 * Enum whose stored or published value is a fixed code (Portuguese, part of the contract), independent of the
 * constant's Java name. Boundaries (SQL, JSON, request parameters) use {@link #code()} and {@code fromCode}, never
 * {@code name()} or {@code valueOf}.
 */
public interface CodedEnum {

    String code();

    static <E extends Enum<E> & CodedEnum> E fromCode(Class<E> type, String code) {
        for (E value : type.getEnumConstants()) if (value.code().equals(code)) return value;
        throw new IllegalArgumentException("Unknown " + type.getSimpleName() + " code: " + code);
    }
}
