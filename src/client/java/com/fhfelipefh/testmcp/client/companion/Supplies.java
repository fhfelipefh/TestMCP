package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.blueprint.Schematic;
import com.fhfelipefh.testmcp.trigger.ChestMemory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

public final class Supplies {

    private Supplies() {
    }

    public static String report(AiPlayer player, ChestMemory memory, Blueprints.Loaded loaded) {
        Schematic schematic = loaded.schematic();
        Map<String, Integer> available = new LinkedHashMap<>(Items.contents(player));
        Chests.known(player, memory).values().forEach(chest ->
                chest.forEach((item, count) -> available.merge(item, count, Integer::sum)));
        StringJoiner needed = new StringJoiner(", ");
        StringJoiner missing = new StringJoiner(", ");
        missing.setEmptyValue("nothing");
        Blueprints.materials(schematic).forEach((item, count) -> {
            needed.add(count + " " + item);
            int short_ = count - available.getOrDefault(item, 0);
            if (short_ > 0) {
                missing.add(short_ + " " + item);
            }
        });
        String text = loaded.name() + ": " + schematic.size() + ", " + schematic.voxels().size() + " blocks"
                + (schematic.author().isEmpty() ? "" : ", by " + schematic.author())
                + ". Materials: " + needed + ". Missing from inventory and known chests: " + missing;
        return Blueprints.unknown(schematic).isEmpty() ? text
                : text + ". Blocks of mods not installed: " + Blueprints.unknown(schematic);
    }
}
