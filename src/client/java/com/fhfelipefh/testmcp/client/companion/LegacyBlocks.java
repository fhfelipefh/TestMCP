package com.fhfelipefh.testmcp.client.companion;

import com.mojang.serialization.Dynamic;
import net.minecraft.util.datafix.fixes.BlockStateData;

import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

final class LegacyBlocks {

    private static final Map<String, String> RENAMED = Map.of(
            "minecraft:grass", "minecraft:short_grass",
            "minecraft:grass_path", "minecraft:dirt_path",
            "minecraft:sign", "minecraft:oak_sign",
            "minecraft:wall_sign", "minecraft:oak_wall_sign",
            "minecraft:stone_slab", "minecraft:smooth_stone_slab");

    private LegacyBlocks() {
    }

    static String state(int id) {
        Dynamic<?> tag = BlockStateData.getTag(id);
        String name = tag.get("Name").asString("minecraft:air");
        Map<String, String> properties = new TreeMap<>();
        tag.get("Properties").asMapOpt().result().ifPresent(entries -> entries.forEach(entry ->
                properties.put(entry.getFirst().asString(""), entry.getSecond().asString(""))));
        String block = RENAMED.getOrDefault(name, name);
        if (properties.isEmpty()) {
            return block;
        }
        StringJoiner joined = new StringJoiner(",", "[", "]");
        properties.forEach((key, value) -> joined.add(key + "=" + value));
        return block + joined;
    }
}
