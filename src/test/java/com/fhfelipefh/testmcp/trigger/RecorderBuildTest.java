package com.fhfelipefh.testmcp.trigger;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecorderBuildTest {

    @Test
    void recordsBuildRelativeAndHuntOncePerEntity() {
        Recorder recorder = new Recorder();
        recorder.begin("faca uma parede", 100, -60, 100);
        recorder.record("ai_build", JsonParser.parseString(
                "{\"fills\":[{\"from\":[101,-60,100],\"to\":[103,-59,100],\"block\":\"oak_planks\"}]}")
                .getAsJsonObject());
        recorder.hunted(1, "minecraft:zombie");
        recorder.hunted(1, "minecraft:zombie");
        recorder.hunted(2, "minecraft:zombie");
        recorder.record("ai_follow", JsonParser.parseString("{}").getAsJsonObject());
        Trigger routine = TriggerParser.parse(recorder.routine().orElseThrow());
        assertEquals(List.of("build", "hunt", "follow"), routine.actions().stream().map(Trigger.Step::action).toList());
        assertTrue(routine.actions().getFirst().data().contains("[1,0,0]"));
        assertEquals(2, routine.actions().get(1).count());
        assertEquals(0, recorder.skipped());
    }
}
