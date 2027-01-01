package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public class EscapeTask implements Task {

    private static final double STRIDE = 24;
    private static final double CLOSE = 3;
    private static final int SAFE_FALL = 3;
    private static final int MOST_FALL = 9;
    private static final int SPARE_HEALTH = 10;
    private static final int STEPS = 120;
    private static final int STEP_TICKS = 40;

    private final Cell goal;
    private Walker walker;
    private Task digging;
    private BlockPos into;
    private int steps;
    private int ticks;

    public EscapeTask(Cell goal) {
        this.goal = goal;
    }

    @Override
    public String describe() {
        return "breaking a way out towards " + goal.x() + " " + goal.y() + " " + goal.z();
    }

    @Override
    public void resume() {
        walker = null;
        digging = null;
        into = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (digging != null) {
            ToolResult result = digging.tick(player);
            if (result != null) {
                digging = null;
                into = result.error() ? null : into;
            }
            return null;
        }
        if (into != null) {
            return step(player);
        }
        if (!player.onGround() && !player.isInWater()) {
            return null;
        }
        if (walker == null) {
            walker = onwards(player);
        }
        Walker.State state = walker.tick(player);
        if (state == Walker.State.MOVING) {
            return null;
        }
        walker = null;
        if (state == Walker.State.ARRIVED) {
            return ToolResult.ok("Found a way out");
        }
        if (steps++ > STEPS) {
            return ToolResult.fail("Still shut in after breaking " + STEPS + " times");
        }
        return carve(player);
    }

    private Walker onwards(AiPlayer player) {
        double left = Math.hypot(goal.x() - player.getX(), goal.z() - player.getZ());
        if (left <= STRIDE) {
            return new Walker(cell -> cell.distance(goal) <= CLOSE, goal);
        }
        double share = STRIDE / left;
        int x = (int) Math.round(player.getX() + (goal.x() - player.getX()) * share);
        int z = (int) Math.round(player.getZ() + (goal.z() - player.getZ()) * share);
        return new Walker(cell -> Math.hypot(cell.x() - x, cell.z() - z) <= CLOSE
                && cell.y() <= goal.y() + SAFE_FALL, new Cell(x, goal.y(), z));
    }

    private ToolResult carve(AiPlayer player) {
        BlockPos feet = player.blockPosition();
        if (feet.getY() > goal.y() + 1 && solid(player, feet.below()) && landing(player, feet.below())) {
            digging = new BreakTask(feet.below());
            return null;
        }
        int dx = goal.x() - feet.getX();
        int dz = goal.z() - feet.getZ();
        Direction east = dx >= 0 ? Direction.EAST : Direction.WEST;
        Direction south = dz >= 0 ? Direction.SOUTH : Direction.NORTH;
        Direction first = Math.abs(dx) >= Math.abs(dz) ? east : south;
        Direction second = first == east ? south : east;
        for (Direction side : List.of(first, second, second.getOpposite(), first.getOpposite())) {
            BlockPos next = feet.relative(side);
            if (!solid(player, next) && !solid(player, next.above())
                    && !solid(player, next.below()) && !landing(player, next.below())) {
                continue;
            }
            List<Task> blocks = new ArrayList<>();
            for (BlockPos pos : List.of(next.above(), next)) {
                if (solid(player, pos)) {
                    blocks.add(new BreakTask(pos));
                }
            }
            into = next;
            ticks = 0;
            digging = blocks.isEmpty() ? null : new SequenceTask(blocks);
            return null;
        }
        return ToolResult.fail("Every side drops too far from " + feet.toShortString());
    }

    private ToolResult step(AiPlayer player) {
        double dx = into.getX() + 0.5 - player.getX();
        double dz = into.getZ() + 0.5 - player.getZ();
        if (Math.hypot(dx, dz) < 0.3 || ticks++ > STEP_TICKS) {
            Walker.halt(player);
            into = null;
            return null;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.zza = 1.0F;
        player.setJumping(player.horizontalCollision && player.onGround());
        return null;
    }

    private static boolean landing(AiPlayer player, BlockPos hole) {
        int allowed = Math.min(MOST_FALL, SAFE_FALL + Math.max(0, (int) player.getHealth() - SPARE_HEALTH));
        for (int down = 1; down <= allowed; down++) {
            BlockPos pos = hole.below(down);
            if (!player.level().getFluidState(pos).isEmpty()) {
                return false;
            }
            if (solid(player, pos)) {
                return true;
            }
        }
        return false;
    }

    private static boolean solid(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        return !state.getCollisionShape(player.level(), pos).isEmpty();
    }
}
