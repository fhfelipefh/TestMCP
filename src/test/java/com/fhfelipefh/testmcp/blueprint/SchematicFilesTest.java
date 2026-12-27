package com.fhfelipefh.testmcp.blueprint;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SchematicFilesTest {

    private static Schematic read(Map<String, Object> root, String name) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Nbt.write(bytes, root);
        return SchematicFiles.read(new ByteArrayInputStream(bytes.toByteArray()), name);
    }

    @Test
    void litematicKeepsStatesAcrossLongBoundaries() throws IOException {
        List<Schematic.Voxel> voxels = new ArrayList<>();
        for (int x = 0; x < 7; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 5; z++) {
                    voxels.add(new Schematic.Voxel(x, y, z, "minecraft:block_" + (x + y * 7 + z * 3) % 19));
                }
            }
        }
        voxels.set(0, new Schematic.Voxel(0, 0, 0, "minecraft:oak_stairs[facing=east,half=top]"));
        Schematic original = new Schematic("me", 7, 3, 5, voxels);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        SchematicFiles.writeLitematic(bytes, original, "house", 4000, 1L);
        Schematic loaded = SchematicFiles.read(new ByteArrayInputStream(bytes.toByteArray()), "a.litematic");
        assertEquals("me", loaded.author());
        assertEquals("7x3x5", loaded.size());
        assertEquals(new HashSet<>(voxels), new HashSet<>(loaded.voxels()));
    }

    @Test
    void spongeReadsVarintsInBothLayouts() throws IOException {
        Map<String, Object> palette = new LinkedHashMap<>();
        palette.put("minecraft:air", 0);
        palette.put("minecraft:stone", 200);
        Map<String, Object> blocks = new LinkedHashMap<>();
        blocks.put("Palette", palette);
        blocks.put("Data", new byte[]{0, (byte) 200, 1});
        Map<String, Object> schematic = new LinkedHashMap<>();
        schematic.put("Width", (short) 2);
        schematic.put("Height", (short) 1);
        schematic.put("Length", (short) 1);
        schematic.put("Blocks", blocks);
        Schematic loaded = read(Map.of("Schematic", schematic), "a.schem");
        assertEquals(List.of(new Schematic.Voxel(0, 0, 0, "minecraft:stone")), loaded.voxels());
    }

    @Test
    void structureFileUsesPaletteAndPositions() throws IOException {
        Map<String, Object> root = Map.of(
                "palette", List.of(Map.of("Name", "minecraft:oak_log", "Properties", Map.of("axis", "x"))),
                "blocks", List.of(Map.of("pos", List.of(3, 2, 1), "state", 0)));
        assertEquals("minecraft:oak_log[axis=x]", read(root, "a.nbt").voxels().getFirst().state());
    }

    @Test
    void damagedAndHugeFilesAreRefused() {
        assertThrows(IOException.class, () -> read(Map.of("blocks", 1), "a.nbt"));
        Map<String, Object> huge = new LinkedHashMap<>();
        huge.put("Width", (short) 2000);
        huge.put("Height", (short) 2000);
        huge.put("Length", (short) 2000);
        assertThrows(IOException.class, () -> read(huge, "a.schem"));
    }
}
