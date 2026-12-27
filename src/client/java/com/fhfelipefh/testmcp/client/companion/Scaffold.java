package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.path.PathFinder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;

final class Scaffold {

    enum State {
        WORKING, READY, FAILED
    }

    private static final double REACH = 4.4;
    private static final int LIMIT_TICKS = 600;
    private static final int RADIUS = 4;

    private final Set<BlockPos> planned;
    private final Deque<BlockPos> pillar = new ArrayDeque<>();
    private Walker walker;
    private BlockPos base;
    private BreakTask breaking;
    private int ticks;
    private boolean arrived;

    Scaffold(Set<BlockPos> planned) {
        this.planned = planned;
    }

    boolean standing() {
        return !pillar.isEmpty() || breaking != null;
    }

    void reset() {
        walker = null;
        base = null;
        ticks = 0;
        arrived = false;
    }

    State climb(AiPlayer player, BlockPos target) {
        if (ticks++ > LIMIT_TICKS) {
            return State.FAILED;
        }
        if (base == null) {
            base = base(player, target);
            if (base == null) {
                return State.FAILED;
            }
            walker = new Walker(cell -> cell.x() == base.getX() && cell.y() == base.getY()
                    && cell.z() == base.getZ(), new Cell(base.getX(), base.getY(), base.getZ()));
        }
        if (pillar.isEmpty() && !arrived) {
            Walker.State walking = walker.tick(player);
            arrived = walking == Walker.State.ARRIVED;
            return walking == Walker.State.FAILED ? State.FAILED : State.WORKING;
        }
        Walker.halt(player);
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(target)) <= REACH && player.onGround()) {
            reset();
            return State.READY;
        }
        BlockPos below = pillar.isEmpty() ? base : pillar.peek().above();
        if (below.getY() >= target.getY() || planned.contains(below)) {
            return State.FAILED;
        }
        if (!Items.hold(player, stack -> stack.getItem() == Blocks.DIRT.asItem())) {
            if (!player.gameMode.isCreative()) {
                return State.FAILED;
            }
            player.getInventory().setItem(player.getInventory().getSelectedSlot(),
                    new ItemStack(Blocks.DIRT.asItem(), 64));
        }
        if (player.getY() < below.getY() + 1.0) {
            player.setJumping(player.onGround());
            return State.WORKING;
        }
        player.setJumping(false);
        BlockPos support = below.below();
        Vec3 point = Vec3.atCenterOf(support).add(0, 0.5, 0);
        Actions.face(player, point);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(point, Direction.UP, support, false));
        if (player.level().getBlockState(below).is(Blocks.DIRT)) {
            pillar.push(below);
        }
        return State.WORKING;
    }

    private BlockPos base(AiPlayer player, BlockPos target) {
        LevelTerrain terrain = new LevelTerrain(player.level());
        BlockPos feet = player.blockPosition();
        BlockPos best = null;
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                for (int y = feet.getY() + 1; y >= feet.getY() - 3; y--) {
                    BlockPos pos = new BlockPos(target.getX() + x, y, target.getZ() + z);
                    if (x == 0 && z == 0 || !PathFinder.standable(terrain, new Cell(pos.getX(), y, pos.getZ()))) {
                        continue;
                    }
                    if (free(player, pos, target) && (best == null || pos.distSqr(feet) < best.distSqr(feet))) {
                        best = pos;
                    }
                    break;
                }
            }
        }
        return best;
    }

    private boolean free(AiPlayer player, BlockPos from, BlockPos target) {
        double eye = player.getEyeHeight();
        for (BlockPos pos = from; pos.getY() <= target.getY() + 1; pos = pos.above()) {
            if (planned.contains(pos) || !player.level().getBlockState(pos).canBeReplaced()) {
                return false;
            }
            if (Vec3.atBottomCenterOf(pos).add(0, eye, 0).distanceTo(Vec3.atCenterOf(target)) <= REACH) {
                return true;
            }
        }
        return false;
    }

    boolean dismantle(AiPlayer player) {
        if (breaking == null) {
            if (pillar.isEmpty()) {
                return true;
            }
            if (!player.onGround()) {
                return false;
            }
            breaking = new BreakTask(pillar.pop());
        }
        if (breaking.tick(player) != null) {
            breaking = null;
        }
        return breaking == null && pillar.isEmpty();
    }
}
