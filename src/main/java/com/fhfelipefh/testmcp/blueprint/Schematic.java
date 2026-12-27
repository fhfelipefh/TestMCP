package com.fhfelipefh.testmcp.blueprint;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public record Schematic(String author, int sizeX, int sizeY, int sizeZ, List<Voxel> voxels) {

    public static final int MAX_BLOCKS = 32768;

    public static final int MAX_VOLUME = 2_000_000;

    public record Voxel(int x, int y, int z, String state) {
    }

    public Schematic {
        if (voxels.isEmpty() || voxels.size() > MAX_BLOCKS) {
            throw new IllegalArgumentException("A blueprint needs between 1 and " + MAX_BLOCKS + " blocks");
        }
        voxels = List.copyOf(voxels);
    }

    public String size() {
        return sizeX + "x" + sizeY + "x" + sizeZ;
    }

    public static String block(String state) {
        int bracket = state.indexOf('[');
        return bracket < 0 ? state : state.substring(0, bracket);
    }

    public static boolean air(String state) {
        String block = block(state);
        return block.equals("minecraft:air") || block.equals("minecraft:cave_air")
                || block.equals("minecraft:void_air") || block.equals("minecraft:structure_void");
    }

    public Schematic turned(int quarters) {
        Schematic turned = this;
        for (int quarter = 0; quarter < Math.floorMod(quarters, 4); quarter++) {
            Schematic from = turned;
            turned = new Schematic(author, from.sizeZ, sizeY, from.sizeX, from.voxels.stream()
                    .map(voxel -> new Voxel(from.sizeZ - 1 - voxel.z(), voxel.y(), voxel.x(), voxel.state()))
                    .toList());
        }
        return turned;
    }

    public Map<String, Integer> blockCounts() {
        Map<String, Integer> counts = new TreeMap<>();
        voxels.forEach(voxel -> counts.merge(block(voxel.state()), 1, Integer::sum));
        return counts;
    }
}
