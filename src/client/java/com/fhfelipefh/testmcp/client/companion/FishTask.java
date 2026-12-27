package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.client.mixin.FishingHookAccessor;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

public class FishTask implements Task {

    private static final int RADIUS = 16;
    private static final int HEIGHT = 4;
    private static final double NEAR = 3.0;
    private static final double FAR = 5.0;
    private static final int SETTLE = 60;
    private static final int CAST_TIMEOUT = 1200;
    private static final int MISSES = 5;
    private static final int LANDING = 40;

    private final int wanted;
    private BlockPos water;
    private Walker walker;
    private int caught;
    private int misses;
    private int ticks;
    private int landing;

    public FishTask(int wanted) {
        this.wanted = wanted;
    }

    @Override
    public String describe() {
        return "fishing " + caught + "/" + wanted;
    }

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (caught >= wanted) {
            if (landing++ < LANDING) {
                return null;
            }
            return ToolResult.ok("Caught " + caught + ". Inventory: " + Items.contents(player));
        }
        if (!Items.hold(player, stack -> !stack.isEmpty()
                && Items.id(stack.getItem()).equals("minecraft:fishing_rod"))) {
            return ToolResult.fail("No fishing rod");
        }
        if (water == null) {
            water = nearest(player);
            if (water == null) {
                return ToolResult.fail("No open water within " + RADIUS);
            }
        }
        if (player.fishing == null) {
            return approachAndCast(player);
        }
        ticks++;
        if (((FishingHookAccessor) player.fishing).testmcp$biting()) {
            reel(player);
            caught++;
            misses = 0;
        } else if (ticks > CAST_TIMEOUT || ticks > SETTLE && !floating(player)) {
            reel(player);
            if (++misses >= MISSES) {
                return caught > 0 ? ToolResult.ok("Caught " + caught)
                        : ToolResult.fail("The line never reached water");
            }
        }
        return null;
    }

    private ToolResult approachAndCast(AiPlayer player) {
        Vec3 surface = Vec3.atCenterOf(water).add(0, 0.5, 0);
        double distance = Math.hypot(player.getX() - surface.x, player.getZ() - surface.z);
        if (distance > FAR) {
            if (walker == null) {
                Cell aim = new Cell(water.getX(), water.getY() + 1, water.getZ());
                walker = new Walker(cell -> Math.hypot(cell.x() - aim.x(), cell.z() - aim.z()) >= NEAR - 1
                        && cell.distance(aim) <= NEAR + 1, aim);
            }
            return walker.tick(player) == Walker.State.FAILED ? ToolResult.fail("Cannot reach the water") : null;
        }
        Walker.halt(player);
        walker = null;
        Actions.face(player, surface);
        if (ticks++ > 10) {
            reel(player);
        }
        return null;
    }

    private void reel(AiPlayer player) {
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        ticks = 0;
    }

    private BlockPos nearest(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RADIUS, -HEIGHT, -RADIUS),
                origin.offset(RADIUS, 0, RADIUS))) {
            if (player.level().hasChunkAt(pos) && open(player, pos) && player.level().getBlockState(pos.above()).isAir()
                    && (best == null || pos.distSqr(origin) < best.distSqr(origin))) {
                best = pos.immutable();
            }
        }
        return best;
    }

    private static boolean floating(AiPlayer player) {
        BlockPos hook = player.fishing.blockPosition();
        return player.level().getFluidState(hook).is(FluidTags.WATER)
                || player.level().getFluidState(hook.below()).is(FluidTags.WATER);
    }

    private static boolean open(AiPlayer player, BlockPos pos) {
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            if (!player.level().getFluidState(near).is(FluidTags.WATER)) {
                return false;
            }
        }
        return true;
    }
}
