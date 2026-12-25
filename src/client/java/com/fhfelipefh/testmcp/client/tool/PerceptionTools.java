package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.security.Consent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class PerceptionTools {

    private static final int MAX_RADIUS = 8;
    private static final int MAX_ENTITY_RANGE = 64;

    private PerceptionTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        Tools.inWorld(runtime, "get_state", "Player position, rotation, health, food, dimension, time and target",
                ToolSpec.schema(), false, Consent.NONE, (minecraft, arguments) -> Tools.done(state(runtime, minecraft)));
        Tools.inWorld(runtime, "get_nearby_blocks", "Non-air blocks around the player in loaded chunks (radius 1-8)",
                ToolSpec.schema("radius:integer"), false, Consent.NONE,
                (minecraft, arguments) -> Tools.done(blocks(minecraft, Tools.integer(arguments, "radius", 3))));
        Tools.inWorld(runtime, "get_entities", "Entities the client currently sees within a range",
                ToolSpec.schema("range:number"), false, Consent.NONE,
                (minecraft, arguments) -> Tools.done(entities(minecraft, Tools.number(arguments, "range", 24))));
        Tools.inWorld(runtime, "get_inventory", "Player inventory and the currently open container slots",
                ToolSpec.schema(), false, Consent.NONE, (minecraft, arguments) -> Tools.done(inventory(minecraft)));
        Tools.add(runtime, "get_events", "Recent events (screens, chat only with consent) after a sequence number",
                ToolSpec.schema("after:integer"), false, Consent.NONE,
                (minecraft, arguments) -> Tools.done(ToolResult.json(runtime.events().since(
                        Tools.integer(arguments, "after", 0), runtime.control().granted(Consent.CHAT)))));
    }

    private static ToolResult state(TestMcpRuntime runtime, Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        JsonObject json = new JsonObject();
        json.addProperty("x", player.getX());
        json.addProperty("y", player.getY());
        json.addProperty("z", player.getZ());
        json.addProperty("yaw", player.getYRot());
        json.addProperty("pitch", player.getXRot());
        json.addProperty("health", player.getHealth());
        json.addProperty("food", player.getFoodData().getFoodLevel());
        json.addProperty("experienceLevel", player.experienceLevel);
        json.addProperty("dimension", minecraft.level.dimension().identifier().toString());
        json.addProperty("timeOfDay", minecraft.level.getOverworldClockTime() % 24000);
        json.addProperty("selectedSlot", player.getInventory().getSelectedSlot());
        json.addProperty("screen", minecraft.gui.screen() == null ? ""
                : minecraft.gui.screen().getClass().getSimpleName());
        json.addProperty("paused", runtime.control().paused());
        json.addProperty("readOnly", runtime.control().readOnly());
        return ToolResult.json(json);
    }

    private static ToolResult blocks(Minecraft minecraft, int requested) {
        int radius = Math.clamp(requested, 1, MAX_RADIUS);
        BlockPos center = minecraft.player.blockPosition();
        JsonArray array = new JsonArray();
        for (BlockPos position : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius),
                center.offset(radius, radius, radius))) {
            if (!minecraft.level.hasChunk(position.getX() >> 4, position.getZ() >> 4)) {
                continue;
            }
            BlockState state = minecraft.level.getBlockState(position);
            if (!state.isAir()) {
                JsonArray entry = new JsonArray();
                entry.add(position.getX());
                entry.add(position.getY());
                entry.add(position.getZ());
                entry.add(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
                array.add(entry);
            }
        }
        return ToolResult.json(array);
    }

    private static ToolResult entities(Minecraft minecraft, double requested) {
        double range = Math.clamp(requested, 1, MAX_ENTITY_RANGE);
        JsonArray array = new JsonArray();
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity == minecraft.player || entity.distanceTo(minecraft.player) > range) {
                continue;
            }
            JsonObject json = new JsonObject();
            json.addProperty("uuid", entity.getStringUUID());
            json.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
            if (!(entity instanceof Player)) {
                json.addProperty("name", entity.getName().getString());
            }
            json.addProperty("x", entity.getX());
            json.addProperty("y", entity.getY());
            json.addProperty("z", entity.getZ());
            if (entity instanceof LivingEntity living) {
                json.addProperty("health", living.getHealth());
            }
            array.add(json);
        }
        return ToolResult.json(array);
    }

    private static ToolResult inventory(Minecraft minecraft) {
        JsonObject json = new JsonObject();
        JsonArray player = new JsonArray();
        for (int i = 0; i < minecraft.player.getInventory().getContainerSize(); i++) {
            add(player, i, minecraft.player.getInventory().getItem(i));
        }
        json.add("inventory", player);
        JsonArray container = new JsonArray();
        for (Slot slot : minecraft.player.containerMenu.slots) {
            add(container, slot.index, slot.getItem());
        }
        json.add("openMenuSlots", container);
        json.addProperty("containerId", minecraft.player.containerMenu.containerId);
        return ToolResult.json(json);
    }

    private static void add(JsonArray array, int slot, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        JsonObject json = new JsonObject();
        json.addProperty("slot", slot);
        json.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        json.addProperty("count", stack.getCount());
        array.add(json);
    }
}
