package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.trigger.ChestMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

import java.util.LinkedHashMap;
import java.util.Map;

final class Chests {

    private static final int SCAN = 24;

    private Chests() {
    }

    static BlockPos position(String key) {
        String[] parts = key.split(", ");
        return new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
    }

    static Map<String, Map<String, Integer>> known(AiPlayer player, ChestMemory memory) {
        Map<String, Map<String, Integer>> chests = new LinkedHashMap<>(
                memory.forWorld(player.level().getServer().getWorldData().getLevelName()));
        chests.keySet().removeIf(key -> player.level().hasChunkAt(position(key))
                && ChestWatcher.containerAt(player.level(), position(key)) == null);
        BlockPos origin = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-SCAN, -SCAN, -SCAN),
                origin.offset(SCAN, SCAN, SCAN))) {
            if (!player.level().hasChunkAt(pos)
                    || player.level().getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity) {
                continue;
            }
            Container container = player.level().getBlockState(pos).hasBlockEntity()
                    ? ChestWatcher.containerAt(player.level(), pos) : null;
            if (container != null) {
                Map<String, Integer> contents = new LinkedHashMap<>();
                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                    ItemStack stack = container.getItem(slot);
                    if (!stack.isEmpty()) {
                        contents.merge(Items.id(stack.getItem()), stack.getCount(), Integer::sum);
                    }
                }
                chests.put(pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), contents);
            }
        }
        return chests;
    }
}
