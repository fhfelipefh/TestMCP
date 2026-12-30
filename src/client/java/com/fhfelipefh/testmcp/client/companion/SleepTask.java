package com.fhfelipefh.testmcp.client.companion;

import java.util.List;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Comparator;
import java.util.Optional;

public class SleepTask implements Task {

    private static final int SCAN = 32;
    private static final int HEIGHT = 8;
    private static final double REACH = 2.5;
    private static final int MAIN = 36;

    private BlockPos bed;
    private Walker walker;
    private BlockPos placed;
    private Task errand;
    private boolean slept;

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public String describe() {
        return slept ? "sleeping until morning" : "going to bed";
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (errand != null) {
            return errand.tick(player) == null ? null : ToolResult.ok("Slept until morning, and took the bed back");
        }
        if (slept) {
            return wake(player);
        }
        if (player.level().dimension() != Level.OVERWORLD) {
            return ToolResult.fail("Beds explode in this dimension");
        }
        if (!player.level().isDarkOutside()) {
            return ToolResult.fail("It is not night yet");
        }
        if (bed == null) {
            bed = find(player).or(() -> place(player)).orElse(null);
            return bed == null ? ToolResult.fail("No bed within " + SCAN + " blocks and none to put down") : null;
        }
        if (Walker.cell(player).distance(aim()) > REACH) {
            if (walker == null) {
                Cell aim = aim();
                walker = new Walker(cell -> cell.distance(aim) <= REACH, aim);
            }
            Walker.State state = walker.tick(player);
            return state == Walker.State.FAILED ? ToolResult.fail("Cannot reach the bed") : null;
        }
        Walker.halt(player);
        Items.hold(player, ItemStack::isEmpty);
        Interactions.use(player, bed, null);
        slept = player.isSleeping();
        return slept ? null : ToolResult.fail("Could not sleep, there may be monsters nearby or the bed is taken");
    }

    private Cell aim() {
        return new Cell(bed.getX(), bed.getY(), bed.getZ());
    }

    private ToolResult wake(AiPlayer player) {
        if (player.isSleeping() && player.level().isDarkOutside()) {
            return null;
        }
        if (player.isSleeping()) {
            player.stopSleepInBed(true, true);
        }
        if (placed == null) {
            return ToolResult.ok(player.level().isDarkOutside() ? "Woke up during the night" : "Slept until morning");
        }
        errand = new SequenceTask(List.of(new BreakTask(placed)));
        return null;
    }

    private static Optional<BlockPos> find(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        return BlockPos.betweenClosedStream(origin.offset(-SCAN, -HEIGHT, -SCAN), origin.offset(SCAN, HEIGHT, SCAN))
                .filter(pos -> player.level().getBlockState(pos).is(BlockTags.BEDS))
                .map(BlockPos::immutable)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
    }

    private Optional<BlockPos> place(AiPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < MAIN; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.typeHolder().is(ItemTags.BEDS)) {
                continue;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos spot = player.blockPosition().relative(side, 2);
                if (player.level().getBlockState(spot).canBeReplaced()
                        && !Interactions.use(player, spot.below(), stack.getItem()).error()
                        && player.level().getBlockState(spot).is(BlockTags.BEDS)) {
                    placed = spot;
                    return Optional.of(spot);
                }
            }
        }
        return Optional.empty();
    }
}
