package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.core.registries.BuiltInRegistries;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class FellTask implements Task {

    private static final int RADIUS = 32;
    private static final int MAX_TREE = 128;
    private static final double REACH = 4.8;
    private static final int STALL_TICKS = 600;

    private int wanted;
    private final boolean deliver;
    private final Set<BlockPos> rejected = new HashSet<>();
    private final Set<Item> kinds = new HashSet<>();
    private final List<BlockPos> logs = new ArrayList<>();
    private final Deque<BlockPos> pillar = new ArrayDeque<>();
    private BlockPos base;
    private BreakTask breaking;
    private Walker walker;
    private Pickup pickup;
    private Task replant;
    private String wood;
    private int replanted;
    private double jumpFrom = Double.NaN;
    private int before = -1;
    private int stalled;
    private int trees;
    private int failures;

    public FellTask(int wanted, boolean deliver) {
        this.wanted = wanted;
        this.deliver = deliver;
    }

    @Override
    public String describe() {
        return "felling trees, " + trees + " done, " + logs.size() + " logs left in this one";
    }

    @Override
    public void resume() {
        breaking = null;
        walker = null;
        jumpFrom = Double.NaN;
        if (replant != null) {
            replant.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (before < 0) {
            before = gained(player, true);
        }
        if (breaking != null) {
            ToolResult result = breaking.tick(player);
            if (result != null) {
                breaking = null;
                walker = null;
                if (!result.error()) {
                    stalled = 0;
                    failures = 0;
                } else if (++failures > 2) {
                    return ToolResult.fail("Cannot finish the tree: " + result.text());
                }
            }
            return null;
        }
        if (replant != null) {
            ToolResult planted = replant.tick(player);
            if (planted != null) {
                replant = null;
                base = null;
                trees++;
                replanted += planted.error() ? 0 : 1;
            }
            return null;
        }
        if (pickup != null) {
            if (pickup.tick(player)) {
                pickup = null;
                replant = new ReplantTask(base, wood);
            }
            return null;
        }
        if (base == null) {
            return gained(player, false) >= wanted ? deliver(player) : next(player);
        }
        logs.removeIf(pos -> !player.level().getBlockState(pos).is(BlockTags.LOGS));
        if (logs.isEmpty()) {
            return dismantle(player);
        }
        if (stalled++ > STALL_TICKS) {
            return ToolResult.fail("Stuck felling the tree at " + base.toShortString() + ", logs left at "
                    + logs.stream().limit(5).map(BlockPos::toShortString).toList());
        }
        BlockPos target = logs.getFirst();
        if (player.onGround() && reachable(player, target)) {
            jumpFrom = Double.NaN;
            player.setJumping(false);
            Walker.halt(player);
            breaking = new BreakTask(target);
            return null;
        }
        return climb(player, target);
    }

    private static boolean reachable(AiPlayer player, BlockPos pos) {
        return player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) <= REACH;
    }

    private ToolResult climb(AiPlayer player, BlockPos target) {
        boolean inColumn = player.getBlockX() == base.getX() && player.getBlockZ() == base.getZ();
        if (!inColumn && pillar.isEmpty()) {
            boolean trunk = player.level().getBlockState(base).is(BlockTags.LOGS);
            if (walker == null && trunk) {
                walker = BreakTask.reaching(target);
            }
            if (walker == null) {
                Cell aim = new Cell(base.getX(), base.getY(), base.getZ());
                walker = new Walker(cell -> cell.x() == aim.x() && cell.z() == aim.z()
                        && Math.abs(cell.y() - aim.y()) <= 1, aim);
            }
            Walker.State state = walker.tick(player);
            if (state == Walker.State.FAILED) {
                return ToolResult.fail("Cannot get under the tree at " + base.toShortString());
            }
            if (state == Walker.State.ARRIVED) {
                Vec3 toward = Vec3.atCenterOf(base).subtract(player.position()).multiply(1, 0, 1);
                Actions.face(player, player.getEyePosition().add(toward));
                player.zza = 0.3F;
            }
            return null;
        }
        walker = null;
        ServerLevel level = player.level();
        if (player.onGround() && player.getY() > target.getY() + 1) {
            return ToolResult.fail("A branch at " + target.toShortString() + " is out of reach from the trunk");
        }
        if (player.onGround() && Double.isNaN(jumpFrom)) {
            double dx = base.getX() + 0.5 - player.getX();
            double dz = base.getZ() + 0.5 - player.getZ();
            if (Math.hypot(dx, dz) > 0.2) {
                Actions.face(player, player.getEyePosition().add(dx, 0, dz));
                player.zza = 0.2F;
                return null;
            }
            Walker.halt(player);
            BlockPos above = player.blockPosition().above(2);
            if (!level.getBlockState(above).isAir()) {
                breaking = new BreakTask(above);
                return null;
            }
            if (!Items.hold(player, FellTask::pillarBlock)) {
                return ToolResult.fail("Need a block to climb to " + target.toShortString());
            }
            jumpFrom = player.getBlockY();
            player.setJumping(true);
            return null;
        }
        if (!Double.isNaN(jumpFrom) && player.getY() > jumpFrom + 1.05) {
            player.setJumping(false);
            BlockPos spot = BlockPos.containing(player.getX(), jumpFrom, player.getZ());
            BlockPos support = spot.below();
            Actions.face(player, Vec3.atCenterOf(support));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(support).add(0, 0.5, 0), Direction.UP, support, false));
            if (!level.getBlockState(spot).isAir()) {
                pillar.push(spot);
                stalled = 0;
            }
            jumpFrom = Double.NaN;
            return null;
        }
        if (!Double.isNaN(jumpFrom)) {
            player.setJumping(player.onGround());
        }
        return null;
    }

    private static boolean pillarBlock(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) {
            return false;
        }
        Block block = item.getBlock();
        return block == Blocks.DIRT || block == Blocks.COBBLESTONE || block.defaultBlockState().is(BlockTags.LOGS);
    }

    private ToolResult dismantle(AiPlayer player) {
        if (!pillar.isEmpty()) {
            if (!player.onGround()) {
                return null;
            }
            BlockPos top = pillar.pop();
            if (!player.level().getBlockState(top).isAir()) {
                breaking = new BreakTask(top);
            }
            return null;
        }
        pickup = new Pickup(Vec3.atCenterOf(base), 9);
        return null;
    }

    private ToolResult deliver(AiPlayer player) {
        int got = gained(player, false);
        if (!deliver) {
            return ToolResult.ok("Felled " + trees + " whole trees and got " + got + " logs, replanted " + replanted);
        }
        ServerPlayer owner = Companion.owner(player.level().getServer());
        if (owner == null || owner.level() != player.level()) {
            return ToolResult.fail("Got " + got + " logs but the owner is not in this dimension");
        }
        if (player.distanceTo(owner) > 3) {
            if (walker == null || stalled++ % 20 == 0) {
                Cell aim = new Cell(owner.getBlockX(), owner.getBlockY(), owner.getBlockZ());
                walker = new Walker(cell -> cell.distance(aim) <= 2, aim);
            }
            return walker.tick(player) == Walker.State.FAILED
                    ? ToolResult.fail("Got " + got + " logs but cannot reach the owner") : null;
        }
        Walker.halt(player);
        int left = wanted;
        for (Item kind : kinds) {
            int amount = Math.min(left, Items.count(player, kind));
            if (amount > 0) {
                Interactions.give(player, owner, kind, amount);
                left -= amount;
            }
        }
        return ToolResult.ok("Felled " + trees + " whole trees and delivered " + (wanted - left) + " logs");
    }

    private int gained(AiPlayer player, boolean start) {
        Inventory inventory = player.getInventory();
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.typeHolder().is(ItemTags.LOGS)) {
                kinds.add(stack.getItem());
                total += stack.getCount();
            }
        }
        return start ? total : total - before;
    }

    private ToolResult next(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        List<BlockPos> candidates = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RADIUS, -6, -RADIUS),
                origin.offset(RADIUS, 12, RADIUS))) {
            if (player.level().hasChunkAt(pos) && player.level().getBlockState(pos).is(BlockTags.LOGS)
                    && !player.level().getBlockState(pos.below()).is(BlockTags.LOGS) && !rejected.contains(pos)) {
                candidates.add(pos.immutable());
            }
        }
        candidates.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
        for (BlockPos candidate : candidates) {
            List<BlockPos> tree = connected(player.level(), candidate);
            if (tree.isEmpty()) {
                rejected.add(candidate);
                continue;
            }
            int floor = tree.getFirst().getY();
            base = tree.stream().filter(pos -> pos.getY() == floor)
                    .min(Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ))
                    .orElse(tree.getFirst());
            wood = BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(base).getBlock()).toString();
            logs.clear();
            logs.addAll(tree);
            stalled = 0;
            return null;
        }
        int got = gained(player, false);
        if (deliver && got > 0) {
            wanted = got;
            return null;
        }
        return ToolResult.fail("No more natural trees nearby, got " + got + " logs");
    }

    private static List<BlockPos> connected(ServerLevel level, BlockPos start) {
        Block kind = level.getBlockState(start).getBlock();
        Set<BlockPos> found = new HashSet<>();
        Deque<BlockPos> open = new ArrayDeque<>();
        open.add(start);
        boolean natural = false;
        while (!open.isEmpty() && found.size() < MAX_TREE) {
            BlockPos pos = open.poll();
            if (!found.add(pos)) {
                continue;
            }
            for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 1, 1))) {
                BlockState state = level.getBlockState(near);
                natural |= state.is(BlockTags.LEAVES);
                if (state.is(kind) && !found.contains(near)) {
                    open.add(near.immutable());
                }
            }
        }
        return natural ? found.stream().sorted(Comparator.comparingInt((BlockPos pos) -> pos.getY())).toList()
                : List.of();
    }
}
