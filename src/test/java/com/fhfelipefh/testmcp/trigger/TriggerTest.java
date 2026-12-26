package com.fhfelipefh.testmcp.trigger;

import java.util.List;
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
        Situation situation = new Situation(8, 20, Map.of("minecraft:bread", 2), false, true, 30, 20, true);
        assertTrue(situation.matches(new Trigger.Condition("health_below", "", 16, 10, "self")));
        assertTrue(situation.matches(new Trigger.Condition("item_below", "minecraft:bread", 16, 3, "self")));
        assertTrue(situation.matches(new Trigger.Condition("owner_far", "", 16, 0, "self")));
        assertFalse(situation.matches(new Trigger.Condition("food_below", "", 16, 10, "self")));
    }

    @Test
    void acceptsHostilesAroundTheOwnerAndOwnerDamage() {
        Trigger guard = parse("{\"name\":\"guard\",\"when\":{\"type\":\"entity_visible\",\"target\":\"hostile\","
                + "\"around\":\"owner\"},\"cooldown_seconds\":0,\"do\":[{\"action\":\"attack\"}]}");
        assertEquals("hostile", guard.when().target());
        assertEquals("owner", guard.when().around());
        assertEquals(0, guard.cooldownSeconds());
        assertTrue(new Situation(20, 20, Map.of(), false, false, 0, 10, true)
                .matches(parse("{\"name\":\"heal\",\"when\":{\"type\":\"owner_hurt\"},"
                        + "\"do\":[{\"action\":\"heal_owner\"}]}").when()));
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

    @Test
    void matchesSpokenPhrasesWithNumbersAndFillsTheStepCount() {
        Trigger wood = parse("{\"name\":\"wood\",\"when\":{\"type\":\"command\",\"phrases\":[\"pegue {n} madeiras\"]},"
                + "\"do\":[{\"action\":\"fell\",\"count\":\"{n}\",\"deliver\":true}]}");
        assertEquals(0, wood.actions().getFirst().count());
        assertTrue(wood.actions().getFirst().deliver());
        assertEquals(14, Phrases.match(wood.when().phrases(), "Pegue 14 madeiras!").orElseThrow().number());
        assertTrue(Phrases.match(wood.when().phrases(), "pegue algumas madeiras").isEmpty());
        assertTrue(Phrases.match(List.of(Phrases.normalize("Poção")), "pocao").isPresent());
    }

    @Test
    void findsSynonymsAndRecordsARoutineWithTheNumberAsAParameter() {
        assertEquals(1.0, Phrases.similarity("pegue {n} madeiras", "me arruma 10 madeiras"));
        assertTrue(Phrases.similarity("pegue {n} madeiras", "nao pegue 3 madeiras") < 1);
        Recorder recorder = new Recorder();
        recorder.begin("Pegue 5 madeiras!");
        recorder.record("ai_fell", JsonParser.parseString("{\"count\":5,\"deliver\":true}").getAsJsonObject());
        recorder.record("reply_request", JsonParser.parseString("{}").getAsJsonObject());
        recorder.record("ai_portal", JsonParser.parseString("{}").getAsJsonObject());
        Trigger routine = TriggerParser.parse(recorder.routine().orElseThrow());
        assertEquals("pegue {n} madeiras", routine.when().phrases().getFirst());
        assertEquals(1, routine.actions().size());
        assertEquals(0, routine.actions().getFirst().count());
    }

    @Test
    void fillsItemAndPlaceSlotsAndReadsStepConditions() {
        Phrases.Slots slots = Phrases.match(List.of("guarde {n} {item} no {place}"),
                "Guarde 3 tábuas de carvalho no baú").orElseThrow();
        assertEquals("tabuas de carvalho", slots.item());
        assertEquals("bau", slots.place());
        Trigger trigger = parse("{\"name\":\"a\",\"when\":{\"type\":\"night\"},\"do\":[{\"action\":\"take\","
                + "\"item\":\"{item}\",\"place\":\"{place}\",\"if\":{\"type\":\"item_below\",\"target\":\"bread\","
                + "\"value\":1}}]}");
        assertEquals("{item}", trigger.actions().getFirst().item());
        assertEquals("minecraft:bread", trigger.actions().getFirst().only().target());
    }
}
