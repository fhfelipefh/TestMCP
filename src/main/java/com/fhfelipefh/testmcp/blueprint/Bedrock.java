package com.fhfelipefh.testmcp.blueprint;

import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

final class Bedrock {

    private static final List<String> WEIRDO = List.of("east", "west", "south", "north");
    private static final List<String> FACING = List.of("down", "up", "north", "south", "west", "east");
    private static final Map<String, String> RENAMED = Map.of(
            "minecraft:grass", "minecraft:grass_block",
            "minecraft:grass_path", "minecraft:dirt_path",
            "minecraft:brick_block", "minecraft:bricks",
            "minecraft:stonebrick", "minecraft:stone_bricks",
            "minecraft:wooden_door", "minecraft:oak_door",
            "minecraft:trapdoor", "minecraft:oak_trapdoor",
            "minecraft:fence_gate", "minecraft:oak_fence_gate",
            "minecraft:lit_pumpkin", "minecraft:jack_o_lantern",
            "minecraft:standing_sign", "minecraft:oak_sign",
            "minecraft:wall_sign", "minecraft:oak_wall_sign");

    private Bedrock() {
    }

    static String state(String name, Map<?, ?> states) {
        String block = RENAMED.getOrDefault(name, name);
        Map<String, String> properties = new TreeMap<>();
        states.forEach((key, value) -> property(block, String.valueOf(key), value, properties));
        if (properties.isEmpty()) {
            return block;
        }
        StringJoiner joined = new StringJoiner(",", "[", "]");
        properties.forEach((key, value) -> joined.add(key + "=" + value));
        return block + joined;
    }

    private static void property(String block, String key, Object value, Map<String, String> properties) {
        int number = value instanceof Number found ? found.intValue() : 0;
        String text = String.valueOf(value);
        switch (key) {
            case "pillar_axis" -> properties.put("axis", text);
            case "minecraft:cardinal_direction", "minecraft:block_face" -> properties.put("facing", text);
            case "minecraft:vertical_half" -> properties.put("type", text);
            case "weirdo_direction" -> properties.put("facing", WEIRDO.get(Math.floorMod(number, WEIRDO.size())));
            case "facing_direction" -> properties.put("facing", FACING.get(Math.floorMod(number, FACING.size())));
            case "upside_down_bit" -> properties.put("half", number == 0 ? "bottom" : "top");
            case "upper_block_bit" -> properties.put("half", number == 0 ? "lower" : "upper");
            case "open_bit" -> properties.put("open", String.valueOf(number != 0));
            case "hanging" -> properties.put("hanging", String.valueOf(number != 0));
            default -> {
            }
        }
    }
}
