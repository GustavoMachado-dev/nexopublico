package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.CodedEnum;
import com.fasterxml.jackson.annotation.JsonValue;

import java.time.OffsetDateTime;

/** Log of sent emails ({@code conta.envio_email}), without content: basis for the daily cap and delivery checks. */
public interface EmailLogPort {

    enum Situation implements CodedEnum {
        SENT("ENVIADO"), CAP_REACHED("RECUSADO_TETO"), FAILED("FALHOU");

        private final String code;

        Situation(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static Situation fromCode(String code) { return CodedEnum.fromCode(Situation.class, code); }
    }

    void register(Long userId, String kind, Situation situation);

    int sentSince(OffsetDateTime since);

    int deleteBefore(OffsetDateTime beforeTime);
}
