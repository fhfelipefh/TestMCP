package com.fhfelipefh.testmcp.client.companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

public final class Blueprint {

    private static final int MAX_BLOCKS = 4096;

    private Blueprint() {
    }

    public static List<BuildTask.Placement> placements(JsonObject arguments) {
        List<BuildTask.Placement> placements = new ArrayList<>();
        if (arguments.has("fills")) {
            for (JsonElement element : arguments.getAsJsonArray("fills")) {
                fill(element.getAsJsonObject(), placements);
            }
        }
        if (arguments.has("blocks")) {
            for (JsonElement element : arguments.getAsJsonArray("blocks")) {
                JsonObject block = element.getAsJsonObject();
                Direction facing = block.has("facing")
                        ? Direction.byName(block.get("facing").getAsString()) : null;
                placements.removeIf(placement -> placement.pos().equals(position(block)));
                placements.add(new BuildTask.Placement(position(block), Items.block(block.get("block").getAsString()),
                        facing));
            }
        }
        if (placements.isEmpty() || placements.size() > MAX_BLOCKS) {
            throw new IllegalArgumentException("Give between 1 and " + MAX_BLOCKS + " blocks");
        }
        return placements;
    }

    private static void fill(JsonObject fill, List<BuildTask.Placement> placements) {
        JsonArray from = fill.getAsJsonArray("from");
        JsonArray to = fill.getAsJsonArray("to");
        int[] low = new int[3];
        int[] high = new int[3];
        long volume = 1;
        for (int axis = 0; axis < 3; axis++) {
            low[axis] = Math.min(from.get(axis).getAsInt(), to.get(axis).getAsInt());
            high[axis] = Math.max(from.get(axis).getAsInt(), to.get(axis).getAsInt());
            volume *= high[axis] - low[axis] + 1L;
        }
        if (volume > MAX_BLOCKS) {
            throw new IllegalArgumentException("A fill is limited to " + MAX_BLOCKS + " blocks");
        }
        boolean hollow = fill.has("hollow") && fill.get("hollow").getAsBoolean();
        for (int x = low[0]; x <= high[0]; x++) {
            for (int y = low[1]; y <= high[1]; y++) {
                for (int z = low[2]; z <= high[2]; z++) {
                    boolean shell = x == low[0] || x == high[0] || y == low[1] || y == high[1]
                            || z == low[2] || z == high[2];
                    if (shell || !hollow) {
                        placements.add(new BuildTask.Placement(new BlockPos(x, y, z),
                                Items.block(fill.get("block").getAsString()), null));
                    }
                }
            }
        }
    }

    private static BlockPos position(JsonObject arguments) {
        return new BlockPos((arguments.has("x") ? arguments.get("x").getAsInt() : 0), (arguments.has("y") ? arguments.get("y").getAsInt() : 0),
                (arguments.has("z") ? arguments.get("z").getAsInt() : 0));
    }
}
