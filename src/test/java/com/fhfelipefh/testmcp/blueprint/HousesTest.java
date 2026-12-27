package com.fhfelipefh.testmcp.blueprint;

import java.util.stream.Stream;
import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HousesTest {

    @Test
    void savingCanNameTheHouseAndAskToRebuildIt() {
        assertEquals(Optional.of(new Houses.Request(Houses.Action.CAPTURE, "", "nas coordenadas 1,-60,2")),
                Houses.parse("Gere um schematic da minha casa e reconstrua igual nas coordenadas 1,-60,2"));
        assertEquals(Optional.of(new Houses.Request(Houses.Action.CAPTURE, "praia", "")),
                Houses.parse("salve esta casa como Praia"));
        assertEquals(Optional.of(new Houses.Request(Houses.Action.CAPTURE, "lake", "")),
                Houses.parse("save my house as lake"));
    }

    @Test
    void theListCanBeAsked() {
        for (String said : List.of("minhas casas", "Quais casas eu tenho salvas?", "list my houses",
                "lista de casas guardadas", "mis casas")) {
            assertEquals(Houses.Action.LIST, Houses.parse(said).orElseThrow().action(), said);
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

    @Test
    void housesCanBeDeletedAndRenamed() {
        assertEquals(Optional.of(new Houses.Request(Houses.Action.DELETE, "praia", "")),
                Houses.parse("Apague a casa Praia"));
        assertEquals(Optional.of(new Houses.Request(Houses.Action.RENAME, "praia", "lago")),
                Houses.parse("renomeie a minha casa praia para lago"));
        assertEquals(Optional.of(new Houses.Request(Houses.Action.RENAME, "a", "b")),
                Houses.parse("rename house a to b"));
    }

    @Test
    void deletingKeepsACopyAndRenamingNeverOverwrites(@TempDir Path folder) throws IOException {
        Files.writeString(folder.resolve("casa_praia.litematic"), "1");
        Files.writeString(folder.resolve("casa_lago.litematic"), "2");
        assertEquals(false, Houses.rename(folder, "praia", "lago"));
        assertEquals(true, Houses.rename(folder, "praia", "serra"));
        assertEquals(true, Houses.delete(folder, "serra"));
        assertEquals(false, Houses.delete(folder, "serra"));
        try (Stream<Path> trash = Files.list(folder.resolve("apagadas"))) {
            assertEquals(1, trash.count());
        }
        assertEquals("2", Files.readString(folder.resolve("casa_lago.litematic")));
    }
}
