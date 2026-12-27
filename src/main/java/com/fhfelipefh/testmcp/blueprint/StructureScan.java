package com.fhfelipefh.testmcp.blueprint;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class StructureScan {

    public interface Lookup {

        String state(int x, int y, int z);
    }

    private record Cell(int x, int y, int z) {
    }

    private static final int SEED_RADIUS = 8;
    private static final int SIDE = 48;
    private static final int BELOW = 8;

    private static final Set<String> TERRAIN = Set.of("grass_block", "dirt", "coarse_dirt", "rooted_dirt", "podzol",
            "mycelium", "stone", "deepslate", "granite", "diorite", "andesite", "tuff", "sand", "red_sand", "gravel",
            "clay", "mud", "water", "lava", "bedrock", "netherrack", "basalt", "soul_sand", "soul_soil", "end_stone",
            "snow", "snow_block", "ice", "short_grass", "tall_grass", "fern", "large_fern", "dead_bush", "vine",
            "kelp", "kelp_plant", "seagrass", "tall_seagrass", "sugar_cane", "dandelion", "poppy", "cornflower",
            "azure_bluet", "oxeye_daisy", "nether_portal", "bubble_column");

    private StructureScan() {
    }

    public static List<Schematic.Voxel> around(Lookup world, int x, int y, int z) {
        Cell origin = new Cell(x, y, z);
        Cell seed = nearest(world, origin);
        if (seed == null) {
            throw new IllegalArgumentException("No building within " + SEED_RADIUS + " blocks");
        }
        List<Schematic.Voxel> voxels = new ArrayList<>();
        Set<Cell> seen = new HashSet<>();
        ArrayDeque<Cell> open = new ArrayDeque<>();
        open.add(seed);
        seen.add(seed);
        while (!open.isEmpty()) {
            Cell cell = open.poll();
            if (voxels.size() >= Schematic.MAX_BLOCKS) {
                throw new IllegalArgumentException("The building has more than " + Schematic.MAX_BLOCKS + " blocks");
            }
            voxels.add(new Schematic.Voxel(cell.x(), cell.y(), cell.z(), world.state(cell.x(), cell.y(), cell.z())));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Cell next = new Cell(cell.x() + dx, cell.y() + dy, cell.z() + dz);
                        if (Math.abs(next.x() - x) <= SIDE && Math.abs(next.z() - z) <= SIDE && next.y() >= y - BELOW
                                && next.y() <= y + SIDE && seen.add(next) && built(world, next)) {
                            open.add(next);
                        }
                    }
                }
            }
        }
        return voxels;
    }

    private static Cell nearest(Lookup world, Cell origin) {
        Cell best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int dx = -SEED_RADIUS; dx <= SEED_RADIUS; dx++) {
            for (int dy = -2; dy <= SEED_RADIUS; dy++) {
                for (int dz = -SEED_RADIUS; dz <= SEED_RADIUS; dz++) {
                    Cell cell = new Cell(origin.x() + dx, origin.y() + dy, origin.z() + dz);
                    int distance = dx * dx + dy * dy + dz * dz;
                    if (distance < bestDistance && built(world, cell)) {
                        best = cell;
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    private static String name(String state) {
        String block = Schematic.block(state);
        return block.substring(block.indexOf(':') + 1);
    }

    private static boolean wildLeaves(String state) {
        return name(state).endsWith("_leaves") && !state.contains("persistent=true");
    }

    private static boolean built(Lookup world, Cell cell) {
        String state = world.state(cell.x(), cell.y(), cell.z());
        String name = name(state);
        if (Schematic.air(state) || TERRAIN.contains(name) || name.endsWith("_ore") || wildLeaves(state)) {
            return false;
        }
        boolean trunk = !name.startsWith("stripped_") && (name.endsWith("_log") || name.endsWith("_stem"));
        return !trunk || !tree(world, cell);
    }

    private static boolean tree(Lookup world, Cell cell) {
        for (int height = 0; height <= 8; height++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (wildLeaves(world.state(cell.x() + dx, cell.y() + height, cell.z() + dz))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
