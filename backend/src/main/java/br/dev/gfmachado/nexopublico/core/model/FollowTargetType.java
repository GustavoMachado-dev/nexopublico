package br.dev.gfmachado.nexopublico.core.model;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * What an account can follow to see its news on the site (docs/spec-contas-ia-infra.md, 4.1).
 *
 *   DEPUTY     roll-call votes and authored legislative proposals
 *   PROPOSAL   processing steps and voting events of the proposal
 *   THEME      legislative proposals introduced with the topic
 *   PLENARY    roll-call voting events in the Plenary
 */
public enum FollowTargetType implements CodedEnum {
    DEPUTY("DEPUTADO"), PROPOSAL("PROPOSICAO"), THEME("TEMA"), PLENARY("PLENARIO");

    private final String code;

    FollowTargetType(String code) { this.code = code; }

    /** Stored or published code: part of the contract, independent of the constant's name. */
    @JsonValue @Override public String code() { return code; }
    @Override public String toString() { return code; }
    public static FollowTargetType fromCode(String code) { return CodedEnum.fromCode(FollowTargetType.class, code); }
}
