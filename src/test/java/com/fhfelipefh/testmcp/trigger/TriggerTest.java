package com.fhfelipefh.testmcp.trigger;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TriggerTest {

    private static Trigger parse(String json) {
        return TriggerParser.parse(JsonParser.parseString(json).getAsJsonObject());
    }

    private static final String HUNTER = """
            {"name":"hunter","when":{"type":"entity_visible","target":"zombie"},
             "do":[{"action":"equip","item":"iron_sword"},{"action":"attack"},
                   {"action":"collect_drops"},{"action":"give_owner","item":"rotten_flesh"}]}""";

    @Test
    void parsesAndNormalisesIdentifiers() {
        Trigger trigger = parse(HUNTER);
        assertEquals("minecraft:zombie", trigger.when().target());
        assertEquals("minecraft:iron_sword", trigger.actions().getFirst().item());
        assertEquals(16, trigger.when().radius());
        assertEquals(5, trigger.cooldownSeconds());
    }

    @Test
    void rejectsPlayersUnknownWordsAndAttackWithoutATarget() {
        assertThrows(IllegalArgumentException.class, () -> parse(HUNTER.replace("zombie", "player")));
        assertThrows(IllegalArgumentException.class, () -> parse(HUNTER.replace("equip", "run_code")));
        assertThrows(IllegalArgumentException.class, () -> parse(
                "{\"name\":\"a\",\"when\":{\"type\":\"night\"},\"do\":[{\"action\":\"attack\"}]}"));
    }

    @Test
    void matchesStateConditions() {
        Situation situation = new Situation(8, 20, Map.of("minecraft:bread", 2), false, true, 30, 20);
        assertTrue(situation.matches(new Trigger.Condition("health_below", "", 16, 10)));
        assertTrue(situation.matches(new Trigger.Condition("item_below", "minecraft:bread", 16, 3)));
        assertTrue(situation.matches(new Trigger.Condition("owner_far", "", 16, 0)));
        assertFalse(situation.matches(new Trigger.Condition("food_below", "", 16, 10)));
    }

    @Test
    void persistsPerWorldAndRemoves(@TempDir Path directory) {
        Path file = directory.resolve("triggers.json");
        new TriggerStore(file).put("world", parse(HUNTER));
        TriggerStore reopened = new TriggerStore(file);
        assertEquals(parse(HUNTER), reopened.forWorld("world").getFirst());
        assertTrue(reopened.forWorld("other").isEmpty());
        assertTrue(reopened.remove("world", "hunter"));
        assertTrue(new TriggerStore(file).forWorld("world").isEmpty());
    }
}
