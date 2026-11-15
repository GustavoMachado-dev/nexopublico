package br.dev.gfmachado.nexopublico.presentation.mapping;

import java.time.LocalDate;
import java.time.ZoneId;

/** "Hoje" e "ano atual" no fuso da Câmara, para os padrões de filtro. */
public final class Dates {

    public static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    private Dates() {}

    public static LocalDate today() {
        return LocalDate.now(BRASILIA);
    }

    public static int currentYear() {
        return today().getYear();
    }
}
