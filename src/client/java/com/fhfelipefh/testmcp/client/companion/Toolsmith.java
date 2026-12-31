package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.phys.AABB;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.List;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class Toolsmith {

    private static final int AROUND = 3;

    private Toolsmith() {
    }

    static boolean has(AiPlayer player, BlockState state) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).isCorrectToolForDrops(state)) {
                return true;
            }
        }
        return false;
    }

    static ToolResult craftStonePickaxe(AiPlayer player) {
        planks(player);
        if (!tableNear(player)) {
            if (Items.count(player, Items.item("crafting_table")) == 0) {
                Interactions.craft(player, Items.item("crafting_table"), 1);
            }
            placeStation(player, "crafting_table");
            planks(player);
        }
        if (Items.count(player, Items.item("stick")) < 2) {
            Interactions.craft(player, Items.item("stick"), 2);
        }
        return Interactions.craft(player, Items.item("stone_pickaxe"), 1);
    }

    private static void planks(AiPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.typeHolder().is(ItemTags.LOGS)) {
                String id = Items.id(stack.getItem()).replace("_log", "_planks").replace("_stem", "_planks");
                Interactions.craft(player, Items.item(id), 8);
                return;
            }
        }
    }

    private static boolean tableNear(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        return BlockPos.betweenClosedStream(origin.offset(-4, -3, -4), origin.offset(4, 3, 4))
                .anyMatch(pos -> player.level().getBlockState(pos).is(Blocks.CRAFTING_TABLE));
    }

    static void placeStation(AiPlayer player, String block) {
        BlockPos origin = player.blockPosition();
        for (BlockPos spot : BlockPos.betweenClosedStream(origin.offset(-AROUND, -1, -AROUND),
                        origin.offset(AROUND, 1, AROUND)).map(BlockPos::immutable)
                .filter(pos -> !player.getBoundingBox().intersects(new AABB(pos))
                        && !player.level().getBlockState(pos.below()).is(Blocks.FARMLAND))
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(origin))).toList()) {
            if (player.level().getBlockState(spot).canBeReplaced()
                    && !player.level().getBlockState(spot.below()).canBeReplaced()
                    && !Interactions.use(player, spot.below(), Items.item(block)).error()) {
                player.stations.add(spot);
                return;
            }
        }
    }

    static List<String> chestsWithPickaxe(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        List<String> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-16, -6, -16), origin.offset(16, 6, 16))) {
            BlockEntity entity = player.level().getBlockEntity(pos);
            if (entity instanceof Container container) {
                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                    ItemStack stack = container.getItem(slot);
                    if (!stack.isEmpty() && stack.typeHolder().is(ItemTags.PICKAXES)) {
                        found.add(Items.id(stack.getItem()) + " at " + pos.toShortString());
                        break;
                    }
                }
            }
        }
        return found;
    }
}
