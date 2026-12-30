package com.fhfelipefh.testmcp.blueprint;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DecorationTest {

    private static final Decoration SIGN = new Decoration(
            new Decoration.Side(List.of("Casa", "do", "Felipe", ""), "red", true),
            new Decoration.Side(List.of("", "atras", "", ""), "black", false), true, List.of());

    private static final Decoration BANNER = new Decoration(Decoration.Side.BLANK, Decoration.Side.BLANK, false,
            List.of(new Decoration.Layer("minecraft:stripe_top", "blue")));

    @Test
    void signTextAndBannerPatternsSurviveALitematicRoundTrip() throws IOException {
        Schematic original = new Schematic("me", 2, 1, 1, List.of(
                new Schematic.Voxel(0, 0, 0, "minecraft:oak_sign[rotation=4]", SIGN),
                new Schematic.Voxel(1, 0, 0, "minecraft:white_banner[rotation=4]", BANNER)));
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        SchematicFiles.writeLitematic(written, original, "house", 1, 0);
        Schematic loaded = SchematicFiles.read(new ByteArrayInputStream(written.toByteArray()), "house.litematic");
        assertEquals(original.voxels(), loaded.voxels());
        assertEquals(original.voxels().getFirst().decoration(), loaded.turned(1).voxels().getFirst().decoration());
    }

    @Test
    void onlyPlainTextIsKeptFromASign() {
        Map<String, Object> click = Map.of("action", "run_command", "command", "/op someone");
        Object component = Map.of("text", "open", "click_event", click, "extra", List.of(Map.of("text", " me")));
        Object legacy = "{\"text\":\"old\",\"clickEvent\":{\"action\":\"run_command\"}}";
        Map<String, Object> data = Map.of("front_text", Map.of("messages", List.of(component, legacy, "{x}")));
        Decoration read = Decoration.read("minecraft:oak_sign", data);
        assertEquals(List.of("open me", "old", "{x}", ""), read.front().lines());
    }

    @Test
    void decorationCostsMaterials() {
        assertEquals(Map.of("minecraft:red_dye", 1, "minecraft:glow_ink_sac", 1, "minecraft:honeycomb", 1),
                SIGN.materials());
        assertEquals(Map.of("minecraft:blue_dye", 1), BANNER.materials());
    }

    @Test
    void otherBlocksKeepNoData() {
        assertEquals(Decoration.NONE, Decoration.read("minecraft:chest", Map.of("Items", List.of())));
    }
}
