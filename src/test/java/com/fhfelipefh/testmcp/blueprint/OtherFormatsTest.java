package com.fhfelipefh.testmcp.blueprint;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OtherFormatsTest {

    @Test
    void readsAClassicSchematicThroughTheLegacyTable() throws IOException {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("Width", (short) 3);
        root.put("Height", (short) 1);
        root.put("Length", (short) 1);
        root.put("Blocks", new byte[]{1, 0, 5});
        root.put("Data", new byte[]{0, 0, 2});
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Nbt.write(bytes, root);

        Schematic schematic = SchematicFiles.read(new ByteArrayInputStream(bytes.toByteArray()), "a.schematic",
                id -> "block_" + id);

        assertEquals(List.of(new Schematic.Voxel(0, 0, 0, "block_16"), new Schematic.Voxel(2, 0, 0, "block_82")),
                schematic.voxels());
    }

    @Test
    void translatesBedrockStates() {
        assertEquals("minecraft:oak_stairs[facing=west,half=top]", Bedrock.state("minecraft:oak_stairs",
                Map.of("weirdo_direction", 1, "upside_down_bit", (byte) 1)));
        assertEquals("minecraft:bricks", Bedrock.state("minecraft:brick_block", Map.of()));
        assertEquals("minecraft:oak_log[axis=x]", Bedrock.state("minecraft:oak_log", Map.of("pillar_axis", "x")));
    }

    @Test
    void readsABedrockStructure() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        tag(bytes, 10, "");
        tag(bytes, 9, "size");
        ints(bytes, 2, 1, 1);
        tag(bytes, 10, "structure");
        tag(bytes, 9, "block_indices");
        bytes.write(9);
        number(bytes, 1, 4);
        ints(bytes, 0, -1);
        tag(bytes, 10, "palette");
        tag(bytes, 10, "default");
        tag(bytes, 9, "block_palette");
        bytes.write(10);
        number(bytes, 1, 4);
        tag(bytes, 8, "name");
        text(bytes, "minecraft:stone");
        tag(bytes, 10, "states");
        for (int end = 0; end < 6; end++) {
            bytes.write(0);
        }

        Schematic schematic = SchematicFiles.read(new ByteArrayInputStream(bytes.toByteArray()), "a.mcstructure");

        assertEquals(List.of(new Schematic.Voxel(0, 0, 0, "minecraft:stone")), schematic.voxels());
    }

    private static void number(ByteArrayOutputStream bytes, int value, int size) {
        for (int index = 0; index < size; index++) {
            bytes.write(value >> 8 * index);
        }
    }

    private static void text(ByteArrayOutputStream bytes, String value) {
        number(bytes, value.length(), 2);
        value.chars().forEach(bytes::write);
    }

    private static void tag(ByteArrayOutputStream bytes, int type, String name) {
        bytes.write(type);
        text(bytes, name);
    }

    private static void ints(ByteArrayOutputStream bytes, int... values) {
        bytes.write(3);
        number(bytes, values.length, 4);
        for (int value : values) {
            number(bytes, value, 4);
        }
    }
}
