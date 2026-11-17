package br.dev.gfmachado.nexopublico.core.model;

import com.fasterxml.jackson.annotation.JsonValue;

/** How the person describes themselves when using the site (self-declared at registration). */
public enum UsageProfile implements CodedEnum {
    STUDENT("ESTUDANTE"), RESEARCHER("PESQUISADOR"), TEACHER("PROFESSOR"), JOURNALIST("JORNALISTA"), PUBLIC_SERVANT("SERVIDOR_PUBLICO"), CITIZEN("CIDADAO"), OTHER("OUTRO");

    private final String code;

    UsageProfile(String code) { this.code = code; }

    /** Stored or published code: part of the contract, independent of the constant's name. */
    @JsonValue @Override public String code() { return code; }
    @Override public String toString() { return code; }
    public static UsageProfile fromCode(String code) { return CodedEnum.fromCode(UsageProfile.class, code); }
}
