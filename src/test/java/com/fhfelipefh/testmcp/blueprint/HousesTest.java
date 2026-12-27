package com.fhfelipefh.testmcp.blueprint;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HousesTest {

    @Test
    void savingCanNameTheHouseAndAskToRebuildIt() {
        assertEquals(Optional.of(new Houses.Request(false, "", "nas coordenadas 1,-60,2")),
                Houses.parse("Gere um schematic da minha casa e reconstrua igual nas coordenadas 1,-60,2"));
        assertEquals(Optional.of(new Houses.Request(false, "praia", "")),
                Houses.parse("salve esta casa como Praia"));
        assertEquals(Optional.of(new Houses.Request(false, "lake", "")),
                Houses.parse("save my house as lake"));
    }

    @Test
    void theListCanBeAsked() {
        for (String said : List.of("minhas casas", "Quais casas eu tenho salvas?", "list my houses",
                "lista de casas guardadas", "mis casas")) {
            assertEquals(true, Houses.parse(said).orElseThrow().list(), said);
        }
        assertEquals(Optional.empty(), Houses.parse("construa a casa praia"));
    }

    @Test
    void unnamedHousesAreNumberedAndNamesBecomeSafeFiles() {
        assertEquals("casa_2", Houses.file("", List.of("casa_1.litematic")));
        assertEquals("casa_do_lago", Houses.file("do Lago!", List.of()));
        assertEquals("casa_etc", Houses.file("casa ../etc", List.of()).replace("casa_casa_", "casa_"));
        assertEquals(List.of("praia"), Houses.names(List.of("casa_praia.litematic", "tower.litematic")));
    }
}
