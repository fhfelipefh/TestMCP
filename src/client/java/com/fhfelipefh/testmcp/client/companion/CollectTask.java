package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CollectTask implements Task {

    private static final int RADIUS = 32;
    private static final int HEIGHT = 16;
    private static final int PICKUP_TICKS = 60;

    private final Block block;
    private final int wanted;
    private final Set<BlockPos> unreachable = new HashSet<>();
    private BlockPos current;
    private BreakTask breaking;
    private Walker pickup;
    private int pickupTicks;
    private int collected;

    public CollectTask(Block block, int wanted) {
        this.block = block;
        this.wanted = wanted;
    }

    @Override
    public void resume() {
        if (breaking != null) {
            breaking.resume();
        }
    }

    @Override
    public String describe() {
        return "collecting " + block.getDescriptionId() + " " + collected + "/" + wanted;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (pickup != null) {
            if (pickup.tick(player) != Walker.State.MOVING || pickupTicks++ > PICKUP_TICKS) {
                Walker.halt(player);
                pickup = null;
            }
            return null;
        }
        if (breaking == null) {
            if (collected >= wanted) {
                return ToolResult.ok("Broke " + collected + ". Inventory: " + Items.contents(player));
            }
            current = nearest(player);
            if (current == null) {
                return ToolResult.fail("Only " + collected + " found nearby. Inventory: " + Items.contents(player));
            }
            BlockState state = player.level().getBlockState(current);
            if (!player.gameMode.isCreative() && state.requiresCorrectToolForDrops() && !hasTool(player, state)) {
                return ToolResult.fail("Breaking this without the right tool drops nothing. Craft the tool first");
            }
            breaking = new BreakTask(current);
        }
        ToolResult result = breaking.tick(player);
        if (result != null) {
            breaking = null;
            if (result.error()) {
                unreachable.add(current);
            } else {
                collected++;
                walkToDrop(player);
            }
        }
        return null;
    }

    private static boolean hasTool(AiPlayer player, BlockState state) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).isCorrectToolForDrops(state)) {
                return true;
            }
        }
        return false;
    }

    private void walkToDrop(AiPlayer player) {
        List<ItemEntity> drops = player.level().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(6));
        if (!drops.isEmpty()) {
            ItemEntity drop = drops.getFirst();
            Cell aim = new Cell(drop.getBlockX(), drop.getBlockY(), drop.getBlockZ());
            pickup = new Walker(cell -> cell.distance(aim) <= 1.0, aim);
            pickupTicks = 0;
        }
    }

    private BlockPos nearest(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos found = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RADIUS, -HEIGHT, -RADIUS),
                origin.offset(RADIUS, HEIGHT, RADIUS))) {
            double distance = pos.distSqr(origin);
            if (distance < best && player.level().hasChunkAt(pos) && player.level().getBlockState(pos).is(block)
                    && !unreachable.contains(pos)) {
                best = distance;
                found = pos.immutable();
            }
        }
        return found;
    }
}
