package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

public final class Items {

    private static final int HOTBAR = 9;
    private static final int MAIN = 36;

    private Items() {
    }

    public static Item item(String id) {
        Identifier key = identifier(id);
        if (!BuiltInRegistries.ITEM.containsKey(key)) {
            throw new IllegalArgumentException("Unknown item " + id);
        }
        return BuiltInRegistries.ITEM.getValue(key);
    }

    public static Block block(String id) {
        Identifier key = identifier(id);
        if (!BuiltInRegistries.BLOCK.containsKey(key)) {
            throw new IllegalArgumentException("Unknown block " + id);
        }
        return BuiltInRegistries.BLOCK.getValue(key);
    }

    public static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    private static Identifier identifier(String id) {
        return Identifier.parse(id.contains(":") ? id : "minecraft:" + id);
    }

    public static int count(AiPlayer player, Item item) {
        Inventory inventory = player.getInventory();
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            total += stack.is(holder -> holder.value() == item) ? stack.getCount() : 0;
        }
        return total;
    }

    public static Map<String, Integer> contents(AiPlayer player) {
        Map<String, Integer> contents = new LinkedHashMap<>();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty()) {
                contents.merge(id(stack.getItem()), stack.getCount(), Integer::sum);
            }
        }
        return contents;
    }

    public static boolean hold(AiPlayer player, Predicate<ItemStack> wanted) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < MAIN; slot++) {
            if (wanted.test(inventory.getItem(slot))) {
                if (slot < HOTBAR) {
                    inventory.setSelectedSlot(slot);
                } else {
                    int selected = inventory.getSelectedSlot();
                    ItemStack held = inventory.getItem(selected);
                    inventory.setItem(selected, inventory.getItem(slot));
                    inventory.setItem(slot, held);
                }
                return true;
            }
        }
        return false;
    }
}
