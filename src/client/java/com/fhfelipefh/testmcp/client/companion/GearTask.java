package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;

import java.util.ArrayList;
import java.util.List;

public class GearTask implements Task {

    private static final int ARROWS = 16;
    private static final List<String> TOOLS = List.of("netherite", "diamond", "iron", "stone", "wooden");
    private static final List<String> ARMOR = List.of("netherite", "diamond", "iron", "leather");
    private static final List<String> PIECES = List.of("sword", "pickaxe", "shield", "chestplate", "leggings",
            "helmet", "boots", "bow", "arrow");

    private final String tier;
    private final ChestMemory memory;
    private final PlaceStore places;
    private final List<String> ready = new ArrayList<>();
    private final List<String> missed = new ArrayList<>();
    private Task errand;
    private int piece;
    private int rank = -1;

    public GearTask(String tier, ChestMemory memory, PlaceStore places) {
        if (!TOOLS.contains(tier)) {
            throw new IllegalArgumentException("tier must be one of " + TOOLS);
        }
        this.tier = tier;
        this.memory = memory;
        this.places = places;
    }

    @Override
    public String describe() {
        return "getting gear" + (errand == null ? "" : ", " + errand.describe());
    }

    @Override
    public void resume() {
        if (errand != null) {
            errand.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (errand != null) {
            ToolResult result = errand.tick(player);
            if (result == null) {
                return null;
            }
            errand = null;
            Walker.halt(player);
            if (result.error()) {
                rank++;
            }
            return null;
        }
        if (piece >= PIECES.size()) {
            return ToolResult.ok("Geared with " + String.join(", ", ready)
                    + (missed.isEmpty() ? "" : ". Could not get " + String.join(", ", missed)));
        }
        String name = PIECES.get(piece);
        if (name.equals("shield") || name.equals("bow") || name.equals("arrow")) {
            return single(player, name);
        }
        List<String> tiers = name.equals("sword") || name.equals("pickaxe") ? TOOLS : ARMOR;
        if (rank < 0) {
            rank = tiers.contains(tier) ? tiers.indexOf(tier) : tiers.size() - 1;
        }
        for (int better = 0; better <= Math.min(rank, tiers.size() - 1); better++) {
            String owned = "minecraft:" + tiers.get(better) + "_" + name;
            if (Items.count(player, Items.item(owned)) > 0) {
                return next(ready, owned);
            }
        }
        if (rank >= tiers.size()) {
            return next(missed, name);
        }
        errand = new MakeTask("minecraft:" + tiers.get(rank) + "_" + name, 1, memory, places).stayingNear();
        return null;
    }

    private ToolResult single(AiPlayer player, String name) {
        int wanted = name.equals("arrow") ? ARROWS : 1;
        int owned = Items.count(player, Items.item(name));
        if (owned >= wanted || rank > 0 && owned > 0) {
            return next(ready, name);
        }
        if (rank > 0) {
            return next(missed, name);
        }
        rank = 0;
        errand = new MakeTask("minecraft:" + name, wanted, memory, places).stayingNear();
        return null;
    }

    private ToolResult next(List<String> list, String name) {
        list.add(name.replace("minecraft:", ""));
        piece++;
        rank = -1;
        return null;
    }
}
