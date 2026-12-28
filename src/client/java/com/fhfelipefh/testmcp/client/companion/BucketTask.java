package com.fhfelipefh.testmcp.client.companion;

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
    private final Set<BlockPos> rejected = new HashSet<>();
    private BlockPos source;
    private Walker walker;

    public BucketTask(String fluid) {
        if (!fluid.equals("lava") && !fluid.equals("water")) {
            throw new IllegalArgumentException("fluid must be lava or water");
        }
        this.fluid = fluid;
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
        Item full = Items.item(fluid + "_bucket");
        Item empty = Items.item("bucket");
        if (Items.count(player, empty) == 0) {
            return ToolResult.fail("No empty bucket. Craft one with 3 iron ingots or ask the owner");
        }
        if (source == null) {
            source = nearest(player);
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
        int before = Items.count(player, full);
        Items.hold(player, stack -> !stack.isEmpty() && stack.getItem() == empty);
        Actions.face(player, new Vec3(center.x, source.getY() + SURFACE, center.z));
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        if (Items.count(player, full) > before) {
            return ToolResult.ok("Got " + fluid + " from " + source.toShortString());
        }
        rejected.add(source);
        source = null;
        return null;
    }

    private BlockPos nearest(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos found = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RADIUS, -HEIGHT, -RADIUS),
                origin.offset(RADIUS, HEIGHT, RADIUS))) {
            double distance = pos.distSqr(origin);
            if (distance >= best || !player.level().hasChunkAt(pos) || rejected.contains(pos)) {
                continue;
            }
            FluidState state = player.level().getFluidState(pos);
            if (state.isSource() && Items.item(fluid + "_bucket") == state.getType().getBucket()
                    && player.level().getBlockState(pos.above()).isAir()) {
                best = distance;
                found = pos.immutable();
            }
        }
        return found;
    }
}
