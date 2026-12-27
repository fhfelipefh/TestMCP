package com.fhfelipefh.testmcp.trigger;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DemonstrationTest {

    @Test
    void mergesRepeatedActionsIntoOneStep() {
        Demonstration demonstration = new Demonstration("colher tudo", 10, -60, 10);
        demonstration.gathered("ai_mine", "minecraft:iron_ore", 1);
        demonstration.gathered("ai_mine", "minecraft:iron_ore", 1);
        demonstration.hunted("minecraft:husk");
        demonstration.hunted("minecraft:husk");
        demonstration.placed(11, -60, 10, "minecraft:dirt");
        demonstration.placed(12, -60, 10, "minecraft:dirt");
        demonstration.stored(true, 1, 2, 3, "minecraft:raw_iron", 2);
        Trigger routine = TriggerParser.parse(demonstration.routine().orElseThrow());
        assertEquals(List.of("mine", "hunt", "build", "deposit"),
                routine.actions().stream().map(Trigger.Step::action).toList());
        assertEquals(2, routine.actions().get(0).count());
        assertEquals(2, routine.actions().get(1).count());
        assertEquals("colher tudo", routine.when().phrases().getFirst());
    }
}
