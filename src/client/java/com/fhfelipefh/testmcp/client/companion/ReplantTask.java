package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

public class ReplantTask implements Task {

    private static final double REACH = 4.4;
    private static final int LEAVES = 40;
    private static final int PATIENCE = 200;

    private final BlockPos spot;
    private final String sapling;
    private Task breaking;
    private Pickup pickup;
    private Walker walker;
    private int broken;
    private int ticks;

    public ReplantTask(BlockPos spot, String log) {
        this.spot = spot;
        this.sapling = log.equals("minecraft:mangrove_log") ? "minecraft:mangrove_propagule"
                : log.replace("_log", "_sapling");
    }

    @Override
    public String describe() {
        return "replanting at " + spot.toShortString();
    }

    @Override
    public void resume() {
        breaking = null;
        walker = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        Item seed = Items.item(sapling);
        if (seed == null) {
            return ToolResult.fail("No sapling for this wood");
        }
        if (breaking != null) {
            if (breaking.tick(player) != null) {
                breaking = null;
            }
            return null;
        }
        if (pickup != null) {
            if (pickup.tick(player)) {
                pickup = null;
            }
            return null;
        }
        if (Items.count(player, seed) == 0) {
            BlockPos leaf = broken < LEAVES ? leaf(player) : null;
            if (leaf != null) {
                broken++;
                breaking = new BreakTask(leaf);
                return null;
            }
            if (broken > 0) {
                broken = LEAVES + 1;
                pickup = new Pickup(Vec3.atCenterOf(spot), 9);
                return ticks++ > 1 ? ToolResult.fail("No sapling dropped") : null;
            }
            return ToolResult.fail("No sapling to replant");
        }
        double distance = player.getEyePosition().distanceTo(Vec3.atCenterOf(spot));
        if (distance > REACH || player.blockPosition().equals(spot)) {
            if (walker == null) {
                Cell aim = new Cell(spot.getX(), spot.getY(), spot.getZ());
                walker = new Walker(cell -> cell.distance(aim) >= 1 && cell.distance(aim) <= 3, aim);
            }
            Walker.State state = walker.tick(player);
            if (state != Walker.State.MOVING) {
                walker = null;
            }
            return ticks++ > PATIENCE ? ToolResult.fail("Cannot get back to replant") : null;
        }
        Walker.halt(player);
        Hands.useBlock(player, spot.below(), Direction.UP, false, seed);
        return player.level().getBlockState(spot).is(BlockTags.SAPLINGS)
                || player.level().getBlockState(spot).getBlock().asItem() == seed
                ? ToolResult.ok("Replanted") : ToolResult.fail("Cannot plant there");
    }

    private BlockPos leaf(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        List<BlockPos> leaves = BlockPos.betweenClosedStream(origin.offset(-4, 0, -4), origin.offset(4, 5, 4))
                .map(BlockPos::immutable)
                .filter(pos -> player.level().getBlockState(pos).is(BlockTags.LEAVES)
                        && player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) <= REACH)
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(origin))).toList();
        return leaves.isEmpty() ? null : leaves.getFirst();
    }
}
