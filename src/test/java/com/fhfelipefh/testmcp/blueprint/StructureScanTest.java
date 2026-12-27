package com.fhfelipefh.testmcp.blueprint;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StructureScanTest {

    @Test
    void takesTheHouseWithItsOrientationsAndLeavesGroundAndTrees() throws IOException {
        Map<String, String> world = new HashMap<>();
        for (int x = -3; x <= 8; x++) {
            for (int z = -3; z <= 8; z++) {
                world.put(x + " 0 " + z, "minecraft:grass_block[snowy=false]");
            }
        }
        world.put("1 1 1", "minecraft:oak_planks");
        world.put("2 1 1", "minecraft:oak_log[axis=x]");
        world.put("2 2 1", "minecraft:ladder[facing=south,waterlogged=false]");
        world.put("6 1 1", "minecraft:oak_log[axis=y]");
        world.put("6 2 1", "minecraft:oak_leaves[persistent=false]");
        world.put("5 1 1", "minecraft:cobblestone");
        List<Schematic.Voxel> found = StructureScan.around(lookup(world), 0, 1, 0);
        Schematic house = SchematicFiles.normalized("test", found);
        assertEquals(3, house.voxels().size());
        assertEquals("2x2x1", house.size());
        assertEquals(1, house.blockCounts().get("minecraft:ladder"));
    }

    @Test
    void sayingThereIsNothingToCopy() {
        assertThrows(IllegalArgumentException.class, () -> StructureScan.around(lookup(Map.of()), 0, 0, 0));
    }

    private static StructureScan.Lookup lookup(Map<String, String> world) {
        return (x, y, z) -> world.getOrDefault(x + " " + y + " " + z, "minecraft:air");
    }
}
