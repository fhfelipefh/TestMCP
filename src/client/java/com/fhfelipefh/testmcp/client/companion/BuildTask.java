package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class BuildTask implements Task {

    public record Placement(BlockPos pos, Block block, Direction facing) {
    }

    private static final double REACH = 4.4;
    private static final int PAUSE_TICKS = 3;
    private static final Direction[] SUPPORTS = {Direction.DOWN, Direction.NORTH, Direction.SOUTH,
            Direction.EAST, Direction.WEST, Direction.UP};

    private final List<Placement> queue = new ArrayList<>();
    private final List<Placement> deferred = new ArrayList<>();
    private final Map<String, Integer> problems = new TreeMap<>();
    private final int total;
    private final boolean replace;
    private int placed;
    private int already;
    private int placedThisPass;
    private int pause;
    private Walker walker;
    private BreakTask clearing;

    public BuildTask(List<Placement> placements, boolean replace) {
        this.replace = replace;
        queue.addAll(placements);
        queue.sort(Comparator.comparingInt((Placement placement) -> placement.pos().getY())
                .thenComparingInt(placement -> placement.pos().getX())
                .thenComparingInt(placement -> placement.pos().getZ()));
        total = queue.size();
    }

    @Override
    public String describe() {
        return "building, " + placed + " placed of " + total;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (pause > 0) {
            pause--;
            return null;
        }
        if (queue.isEmpty()) {
            if (deferred.isEmpty() || placedThisPass == 0) {
                return report();
            }
            queue.addAll(deferred);
            deferred.clear();
            problems.clear();
            placedThisPass = 0;
        }
        Placement next = queue.getFirst();
        ServerLevel level = player.level();
        if (!level.hasChunkAt(next.pos())) {
            return skip("unloaded chunk", false);
        }
        BlockState state = level.getBlockState(next.pos());
        if (state.is(next.block()) || next.block() == Blocks.AIR && state.isAir()) {
            already++;
            return done();
        }
        if (!replace && next.block() != Blocks.AIR && !state.canBeReplaced()) {
            return skip("occupied, pass replace true only if the owner wants it replaced", false);
        }
        if (clearing != null || !state.canBeReplaced()) {
            return clear(player, next);
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(next.pos())) > REACH + 0.4
                || player.getBoundingBox().intersects(Vec3.atLowerCornerOf(next.pos()),
                Vec3.atLowerCornerOf(next.pos().offset(1, 1, 1)))) {
            if (walker == null) {
                walker = BreakTask.reaching(next.pos());
            }
            return walker.tick(player) == Walker.State.FAILED ? skip("out of reach", true) : null;
        }
        Walker.halt(player);
        return place(player, next);
    }

    private ToolResult clear(AiPlayer player, Placement next) {
        if (clearing == null) {
            clearing = new BreakTask(next.pos());
        }
        ToolResult result = clearing.tick(player);
        if (result == null) {
            return null;
        }
        clearing = null;
        if (result.error()) {
            return skip("could not clear", true);
        }
        return next.block() == Blocks.AIR ? done() : null;
    }

    private ToolResult place(AiPlayer player, Placement next) {
        Item item = next.block().asItem();
        if (player.gameMode.isCreative() && Items.count(player, item) == 0) {
            player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(item, 64));
        }
        if (!Items.hold(player, stack -> !stack.isEmpty() && stack.getItem() == item)) {
            return skip("missing item " + Items.id(item), false);
        }
        for (Direction direction : SUPPORTS) {
            BlockPos support = next.pos().relative(direction);
            if (player.level().getBlockState(support).canBeReplaced()) {
                continue;
            }
            Direction face = direction.getOpposite();
            Vec3 point = Vec3.atCenterOf(support).add(face.getStepX() * 0.5, face.getStepY() * 0.5,
                    face.getStepZ() * 0.5);
            Actions.face(player, point);
            if (next.facing() != null) {
                player.setYRot(next.facing().toYRot());
                player.setYHeadRot(next.facing().toYRot());
            }
            player.setShiftKeyDown(true);
            player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(point, face, support, false));
            player.setShiftKeyDown(false);
            if (player.level().getBlockState(next.pos()).is(next.block())) {
                placed++;
                placedThisPass++;
                pause = PAUSE_TICKS;
                return done();
            }
        }
        return skip("no support or not placeable", true);
    }

    private ToolResult done() {
        queue.removeFirst();
        walker = null;
        return null;
    }

    private ToolResult skip(String reason, boolean retry) {
        Placement placement = queue.removeFirst();
        walker = null;
        if (retry) {
            deferred.add(placement);
        }
        problems.merge(reason, 1, Integer::sum);
        return null;
    }

    private ToolResult report() {
        String text = "Placed " + placed + ", already there " + already + ", of " + total
                + (problems.isEmpty() ? "" : ". Problems: " + problems);
        return placed + already >= total ? ToolResult.ok(text) : ToolResult.fail(text);
    }
}
