package com.fhfelipefh.testmcp.trigger;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoutineLimitsTest {

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    @Test
    void openPhrasesAcceptSynonymsPluralsAndFillers() {
        List<String> phrases = List.of("guarde {item} no bau");
        assertEquals("ferro", Phrases.match(phrases, "Guarde ferro no baú").orElseThrow().item());
        assertEquals("ferro", Phrases.match(phrases, "guarda o ferro no bau por favor").orElseThrow().item());
        assertEquals("tabua de carvalho",
                Phrases.match(List.of("pegue {n} {item}"), "me traga 3 tabua de carvalho").orElseThrow().item());
        assertTrue(Phrases.match(phrases, "mate o ferro no bau").isEmpty());
        assertTrue(Phrases.match(List.of("{item}"), "qualquer coisa").orElseThrow().item().startsWith("qualquer"));
    }

    @Test
    void recordsBreakingAndUsingBlocks() {
        Recorder recorder = new Recorder();
        recorder.begin("abra a porta e quebre o vidro");
        recorder.record("ai_use", json("{\"x\":1,\"y\":2,\"z\":3}"));
        recorder.record("ai_break", json("{\"x\":4,\"y\":5,\"z\":6}"));
        recorder.record("ai_use", json("{\"item\":\"bread\"}"));
        recorder.record("ai_attack", json("{\"entity_id\":7}"));
        Trigger routine = TriggerParser.parse(recorder.routine().orElseThrow());
        assertEquals(List.of("use", "break"), routine.actions().stream().map(Trigger.Step::action).toList());
        assertEquals(2, recorder.skipped());
    }

    @Test
    void breakAndUseNeedAPosition() {
        for (String action : List.of("break", "use")) {
            assertThrows(IllegalArgumentException.class, () -> TriggerParser.parse(json(
                    "{\"name\":\"a\",\"when\":{\"type\":\"night\"},\"do\":[{\"action\":\"" + action + "\"}]}")));
        }
    }

    @Test
    void chestMemorySurvivesARestartAndForgetsEmptyChests(@TempDir Path folder) {
        Path file = folder.resolve("chests.json");
        new ChestMemory(file).remember("world", "1, 2, 3", Map.of("minecraft:iron_ingot", 7));
        ChestMemory reopened = new ChestMemory(file);
        assertEquals(7, reopened.forWorld("world").get("1, 2, 3").get("minecraft:iron_ingot"));
        reopened.remember("world", "1, 2, 3", Map.of());
        assertTrue(new ChestMemory(file).forWorld("world").isEmpty());
    }
}
