package com.fhfelipefh.testmcp.client.companion;

import java.util.HashSet;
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
    private static final int ACCESS_RADIUS = 8;
    private static final float BRIDGE_SPEED = 0.4F;

    private final Set<BlockPos> planned;
    private final Deque<BlockPos> pillar = new ArrayDeque<>();
    private Walker walker;
    private BlockPos base;
    private BreakTask breaking;
    private int ticks;
    private boolean arrived;
    private boolean bridging;
    private boolean over;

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
        bridging = false;
        over = false;
    }

    State climb(AiPlayer player, BlockPos target) {
        if (ticks++ > LIMIT_TICKS) {
            return State.FAILED;
        }
        if (base == null) {
            base = reachable(player, bases(player, target), target);
            if (base == null) {
                bridging = true;
                base = reachable(player, beside(player, target), target);
            }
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
        if (over) {
            return bridge(player, target);
        }
        Walker.halt(player);
        if (bridging && player.onGround() && player.getBlockY() >= target.getY() - 1) {
            over = true;
            return State.WORKING;
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(target)) <= REACH && player.onGround()) {
            reset();
            return State.READY;
        }
        BlockPos below = pillar.isEmpty() ? base : pillar.peek().above();
        if (below.getY() >= target.getY() || planned.contains(below)) {
            return State.FAILED;
        }
        if (!holdDirt(player)) {
            return State.FAILED;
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

    private static BlockPos reachable(AiPlayer player, Set<Cell> spots, BlockPos target) {
        if (spots.isEmpty()) {
            return null;
        }
        PathFinder.Path path = PathFinder.find(new LevelTerrain(player.level()), Walker.cell(player), spots::contains,
                new Cell(target.getX(), player.blockPosition().getY(), target.getZ()), PathFinder.DEFAULT_NODES);
        if (!path.reached()) {
            return null;
        }
        Cell end = path.cells().getLast();
        return new BlockPos(end.x(), end.y(), end.z());
    }

    private Set<Cell> bases(AiPlayer player, BlockPos target) {
        LevelTerrain terrain = new LevelTerrain(player.level());
        int ground = player.blockPosition().getY();
        Set<Cell> spots = new HashSet<>();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                for (int y = ground + 1; y >= ground - 3; y--) {
                    BlockPos pos = new BlockPos(target.getX() + x, y, target.getZ() + z);
                    Cell cell = new Cell(pos.getX(), y, pos.getZ());
                    if (x == 0 && z == 0 || !PathFinder.standable(terrain, cell)) {
                        continue;
                    }
                    if (free(player, pos, target)) {
                        spots.add(cell);
                    }
                    break;
                }
            }
        }
        return spots;
    }

    private State bridge(AiPlayer player, BlockPos target) {
        if (!player.onGround()) {
            return State.WORKING;
        }
        Walker.halt(player);
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(target)) <= REACH
                && BreakTask.within(target).test(Walker.cell(player))) {
            reset();
            return State.READY;
        }
        BlockPos feet = player.blockPosition();
        int dx = target.getX() - feet.getX();
        int dz = target.getZ() - feet.getZ();
        Direction toward = Math.abs(dx) >= Math.abs(dz) ? dx > 0 ? Direction.EAST : Direction.WEST
                : dz > 0 ? Direction.SOUTH : Direction.NORTH;
        BlockPos ahead = feet.relative(toward);
        boolean step = !player.level().getBlockState(ahead).canBeReplaced();
        BlockPos floor = ahead.below();
        if (!step && player.level().getBlockState(floor).canBeReplaced()) {
            if (!holdDirt(player)) {
                return State.FAILED;
            }
            BlockPos support = feet.below();
            Vec3 point = Vec3.atCenterOf(support).add(toward.getStepX() * 0.5, 0, toward.getStepZ() * 0.5);
            Actions.face(player, point);
            player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(point, toward, support, false));
            if (!player.level().getBlockState(floor).is(Blocks.DIRT)) {
                return State.FAILED;
            }
            pillar.push(floor);
            return State.WORKING;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-(ahead.getX() + 0.5 - player.getX()),
                ahead.getZ() + 0.5 - player.getZ()));
        Placing.face(player, yaw, 0);
        player.zza = BRIDGE_SPEED;
        player.setJumping(step);
        return State.WORKING;
    }

    private boolean holdDirt(AiPlayer player) {
        if (Items.hold(player, stack -> stack.getItem() == Blocks.DIRT.asItem())) {
            return true;
        }
        if (!player.gameMode.isCreative()) {
            return false;
        }
        player.getInventory().setItem(player.getInventory().getSelectedSlot(),
                new ItemStack(Blocks.DIRT.asItem(), 64));
        return true;
    }

    private Set<Cell> beside(AiPlayer player, BlockPos target) {
        LevelTerrain terrain = new LevelTerrain(player.level());
        int ground = player.blockPosition().getY();
        Set<Cell> spots = new HashSet<>();
        for (int x = -ACCESS_RADIUS; x <= ACCESS_RADIUS; x++) {
            for (int z = -ACCESS_RADIUS; z <= ACCESS_RADIUS; z++) {
                BlockPos pos = new BlockPos(target.getX() + x, ground, target.getZ() + z);
                Cell cell = new Cell(pos.getX(), ground, pos.getZ());
                if (PathFinder.standable(terrain, cell) && clear(player, pos, target.getY())) {
                    spots.add(cell);
                }
            }
        }
        return spots;
    }

    private boolean clear(AiPlayer player, BlockPos from, int height) {
        for (BlockPos pos = from; pos.getY() <= height + 1; pos = pos.above()) {
            if (planned.contains(pos) || !player.level().getBlockState(pos).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    private boolean free(AiPlayer player, BlockPos from, BlockPos target) {
        double eye = player.getEyeHeight();
        for (BlockPos pos = from; pos.getY() <= target.getY() + 1; pos = pos.above()) {
            if (planned.contains(pos) || !player.level().getBlockState(pos).canBeReplaced()
                    || !player.level().getBlockState(pos.above()).canBeReplaced()) {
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
