package com.fhfelipefh.testmcp.trigger;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RoutineFileTest {

    @TempDir
    Path directory;

    private static final String ROUTINE = """
            {"name":"madeira","when":{"type":"command","phrases":["pegue {n} madeiras"]},
            "do":[{"action":"fell","count":"{n}","deliver":true},
            {"action":"goto","place":"casa","if":{"type":"night"}},
            {"action":"use","x":1,"y":2,"z":3,"while":{"type":"food_below","value":6}}]}
            """;

    @Test
    void exportedRoutinesReadBackEqual() {
        Trigger original = TriggerParser.parse(JsonParser.parseString(ROUTINE).getAsJsonObject());
        RoutineFile.write(directory, "shared", List.of(original));
        assertEquals(List.of(original), RoutineFile.read(directory, "shared"));
        assertEquals(Set.of("casa"), RoutineFile.places(List.of(original)));
    }

    @Test
    void fileNamesCannotLeaveTheFolder() {
        assertThrows(IllegalArgumentException.class, () -> RoutineFile.read(directory, "../token"));
    }
}
