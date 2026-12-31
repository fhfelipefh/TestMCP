package com.fhfelipefh.testmcp.blueprint;

import java.util.List;
import java.util.Set;

public record Display(int x, int y, int z, String kind, String facing, float yaw, List<String> items) {

    public static final String FRAME = "minecraft:item_frame";
    public static final String GLOW_FRAME = "minecraft:glow_item_frame";
    public static final String STAND = "minecraft:armor_stand";
    public static final Set<String> KINDS = Set.of(FRAME, GLOW_FRAME, STAND);
    public static final List<String> FACINGS = List.of("down", "up", "north", "south", "west", "east");
    public static final List<String> SLOTS = List.of("head", "chest", "legs", "feet", "mainhand", "offhand");

    private static final List<String> CLOCKWISE = List.of("north", "east", "south", "west");

    public Display {
        items = List.copyOf(items);
    }

    public boolean stand() {
        return kind.equals(STAND);
    }

    public Display at(int newX, int newY, int newZ) {
        return new Display(newX, newY, newZ, kind, facing, yaw, items);
    }

    public Display turned(int depth) {
        int side = CLOCKWISE.indexOf(facing);
        return new Display(depth - 1 - z, y, x, kind, side < 0 ? facing : CLOCKWISE.get((side + 1) % 4),
                (yaw + 90) % 360, items);
    }
}
