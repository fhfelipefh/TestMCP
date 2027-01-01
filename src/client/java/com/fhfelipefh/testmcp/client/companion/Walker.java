package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.path.PathFinder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Predicate;

public class Walker {

    public enum State {
        MOVING,
        ARRIVED,
        FAILED
    }

    private static final int STUCK_TICKS = 40;
    private static final int MAX_REPATHS = 6;
    private static final double PROGRESS = 8;

    private final Predicate<Cell> goal;
    private final Cell aim;
    private List<Cell> path;
    private int index;
    private int stalled;
    private int repaths;
    private double best;
    private boolean complete;
    private double closest = Double.MAX_VALUE;

    public Walker(Predicate<Cell> goal, Cell aim) {
        this.goal = goal;
        this.aim = aim;
    }

    public static Cell cell(AiPlayer player) {
        return new Cell((int) Math.floor(player.getX()), (int) Math.floor(player.getY() + 0.2),
                (int) Math.floor(player.getZ()));
    }

    public State tick(AiPlayer player) {
        if (goal.test(cell(player)) && (player.onGround() || player.isInWater() || player.onClimbable())) {
            halt(player);
            return State.ARRIVED;
        }
        if (path == null || index >= path.size() || stalled > STUCK_TICKS) {
            double left = cell(player).distance(aim);
            if (left < closest - PROGRESS) {
                closest = left;
                repaths = 0;
            }
            if (repaths++ >= MAX_REPATHS || (path != null && !complete && path.size() <= 1)) {
                halt(player);
                return State.FAILED;
            }
            PathFinder.Path found = PathFinder.find(new LevelTerrain(player.level()), cell(player), goal, aim,
                    PathFinder.DEFAULT_NODES);
            path = found.cells();
            complete = found.reached();
            index = 0;
            stalled = 0;
            best = Double.MAX_VALUE;
        }
        follow(player);
        return State.MOVING;
    }

    private void follow(AiPlayer player) {
        Cell next = path.get(index);
        double dx = next.x() + 0.5 - player.getX();
        double dz = next.z() + 0.5 - player.getZ();
        double horizontal = Math.hypot(dx, dz);
        double rise = next.y() - player.getY();
        boolean ladder = player.onClimbable();
        if (horizontal < 0.35 && Math.abs(rise) < (ladder ? 0.3 : 1.1)) {
            index++;
            stalled = 0;
            best = Double.MAX_VALUE;
            return;
        }
        double remaining = horizontal + Math.abs(rise);
        if (remaining < best - 0.05) {
            best = remaining;
            stalled = 0;
        } else {
            stalled++;
        }
        openDoor(player, new BlockPos(next.x(), next.y(), next.z()));
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot(0);
        player.zza = ladder && horizontal < 0.2 ? 0.0F : ladder ? 0.4F : 1.0F;
        player.xxa = 0.0F;
        player.setSprinting(player.level().dimension() != Level.NETHER && path.size() - index > 6);
        player.setJumping(ladder && rise > 0.1 || player.isInWater() && rise > -0.5
                || rise > 0.6 && horizontal < 1.4
                || !ladder && player.horizontalCollision && player.onGround());
    }

    private static void openDoor(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        if (state.is(BlockTags.WOODEN_DOORS) && !state.getValue(DoorBlock.OPEN)
                && player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) < 3) {
            player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        }
    }

    public static void halt(AiPlayer player) {
        player.zza = 0.0F;
        player.xxa = 0.0F;
        player.setJumping(false);
        player.setSprinting(false);
        player.setShiftKeyDown(false);
    }
}
