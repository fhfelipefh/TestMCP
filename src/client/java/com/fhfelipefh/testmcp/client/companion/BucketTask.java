package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.Direction;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

public class BucketTask implements Task {

    private static final int RADIUS = 32;
    private static final int HEIGHT = 12;
    private static final double REACH = 4.0;
    private static final double SURFACE = 0.8;

    private final String fluid;
    private final boolean endless;
    private String empty = "bucket";
    private String full;
    private final Set<BlockPos> rejected = new HashSet<>();
    private BlockPos source;
    private Walker walker;

    public BucketTask(String fluid) {
        this(fluid, false);
    }

    static BucketTask bottle() {
        BucketTask task = new BucketTask("water", true);
        task.empty = "glass_bottle";
        task.full = "potion";
        return task;
    }

    BucketTask(String fluid, boolean endless) {
        this.endless = endless;
        if (!fluid.equals("lava") && !fluid.equals("water")) {
            throw new IllegalArgumentException("fluid must be lava or water");
        }
        this.fluid = fluid;
        this.full = fluid + "_bucket";
    }

    @Override
    public String describe() {
        return "filling a bucket with " + fluid;
    }

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        Item filled = Items.item(full);
        Item vessel = Items.item(empty);
        if (Items.count(player, vessel) == 0) {
            return ToolResult.fail("No empty " + empty + ". Craft one or ask the owner");
        }
        if (source == null) {
            source = nearest(player, fluid, endless, rejected);
            walker = null;
            if (source == null) {
                return ToolResult.fail("No reachable " + fluid + " source in loaded chunks within " + RADIUS);
            }
        }
        Vec3 center = Vec3.atCenterOf(source);
        if (player.getEyePosition().distanceTo(center) > REACH || !player.onGround()) {
            if (walker == null) {
                Cell aim = new Cell(source.getX(), source.getY(), source.getZ());
                walker = new Walker(cell -> !cell.equals(aim)
                        && center.distanceTo(new Vec3(cell.x() + 0.5, cell.y() + 1.62, cell.z() + 0.5)) <= REACH - 0.3,
                        aim);
            }
            if (walker.tick(player) == Walker.State.FAILED) {
                rejected.add(source);
                source = null;
            }
            return null;
        }
        Walker.halt(player);
        int before = Items.count(player, filled);
        Items.hold(player, stack -> !stack.isEmpty() && stack.getItem() == vessel);
        Actions.face(player, new Vec3(center.x, source.getY() + SURFACE, center.z));
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        if (Items.count(player, filled) > before) {
            return ToolResult.ok("Got " + fluid + " from " + source.toShortString());
        }
        rejected.add(source);
        source = null;
        return null;
    }

    static boolean reservoir(AiPlayer player) {
        return nearest(player, "water", true, Set.of()) != null;
    }

    private static long surrounding(AiPlayer player, BlockPos pos) {
        return Direction.Plane.HORIZONTAL.stream()
                .filter(side -> player.level().getFluidState(pos.relative(side)).isSource()).count();
    }

    private static BlockPos nearest(AiPlayer player, String fluid, boolean endless, Set<BlockPos> rejected) {
        BlockPos origin = player.blockPosition();
        BlockPos found = null;
        double best = Double.MAX_VALUE;
        long deepest = 0;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RADIUS, -HEIGHT, -RADIUS),
                origin.offset(RADIUS, HEIGHT, RADIUS))) {
            double distance = pos.distSqr(origin);
            if (!endless && distance >= best || !player.level().hasChunkAt(pos) || rejected.contains(pos)) {
                continue;
            }
            FluidState state = player.level().getFluidState(pos);
            if (state.isSource() && Items.item(fluid + "_bucket") == state.getType().getBucket()
                    && player.level().getBlockState(pos.above()).isAir()) {
                long around = endless ? surrounding(player, pos) : 0;
                if (endless && (!player.level().getBlockState(pos).is(Blocks.WATER) || around < 2
                        || around < deepest || around == deepest && distance >= best)) {
                    continue;
                }
                deepest = around;
                best = distance;
                found = pos.immutable();
            }
        }
        return found;
    }
}
