package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.level.block.FlowerPotBlock;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.HashSet;
import java.util.stream.Collectors;
import net.minecraft.world.level.block.DoorBlock;
import java.util.EnumMap;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.item.BlockItem;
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

    public record Placement(BlockPos pos, Block block, Direction facing, BlockState state) {

        public Placement(BlockPos pos, Block block, Direction facing) {
            this(pos, block, facing, null);
        }
    }

    private static final double REACH = 4.4;
    private static final int PAUSE_TICKS = 3;
    private static final int PLACEMENT_TICKS = 200;
    private static final int CLIMB_AFTER = 40;
    private static final int CLIMB_HEIGHT = 5;
    private static final Direction[] SUPPORTS = {Direction.DOWN, Direction.NORTH, Direction.SOUTH,
            Direction.EAST, Direction.WEST, Direction.UP};

    private final List<Placement> queue = new ArrayList<>();
    private final List<Placement> deferred = new ArrayList<>();
    private final Map<String, Integer> problems = new TreeMap<>();
    private final Map<String, Integer> pending = new TreeMap<>();
    private final List<String> unfinished = new ArrayList<>();
    private final int total;
    private final boolean replace;
    private int placed;
    private int already;
    private final Map<Placement, String> misaligned = new LinkedHashMap<>();
    private final Set<Placement> redone = new HashSet<>();
    private Placement redoing;
    private BreakTask removing;
    private Pickup collecting;
    private int placedThisPass;
    private int pause;
    private Walker walker;
    private BreakTask clearing;
    private final Scaffold scaffold;
    private boolean climbing;
    private BlockPos crossing;
    private final Set<BlockPos> waited = new HashSet<>();
    private Placement current;
    private int attempts;

    public BuildTask(List<Placement> placements, boolean replace) {
        this.replace = replace;
        queue.addAll(placements);
        queue.sort(order());
        total = queue.size();
        scaffold = new Scaffold(queue.stream().map(Placement::pos).collect(Collectors.toSet()));
    }

    public static Comparator<Placement> order() {
        return Comparator.comparing((Placement placement) -> placement.block() instanceof DoorBlock)
                .thenComparingInt(placement -> placement.pos().getY())
                .thenComparingInt(placement -> placement.state() == null ? 0 : Placing.dependency(placement.state()))
                .thenComparingInt(placement -> placement.pos().getX())
                .thenComparingInt(placement -> placement.pos().getZ());
    }

    @Override
    public void resume() {
        walker = null;
        scaffold.reset();
        if (clearing != null) {
            clearing.resume();
        }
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
        if (collecting != null) {
            if (collecting.tick(player)) {
                collecting = null;
            }
            return null;
        }
        if (removing != null) {
            return redo(player);
        }
        if (queue.isEmpty()) {
            if (scaffold.standing()) {
                scaffold.dismantle(player);
                return null;
            }
            if (deferred.isEmpty() || placedThisPass == 0) {
                redoing = misaligned.keySet().stream().filter(placement -> !redone.contains(placement)
                        && fits(player, placement)).findFirst().orElse(null);
                if (redoing != null) {
                    redone.add(redoing);
                    removing = new BreakTask(redoing.pos());
                    return null;
                }
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
                return report();
            }
            queue.addAll(deferred);
            deferred.clear();
            pending.clear();
            unfinished.clear();
            placedThisPass = 0;
        }
        Placement next = queue.getFirst();
        ServerLevel level = player.level();
        if (!level.hasChunkAt(next.pos())) {
            return skip("unloaded chunk", false);
        }
        BlockState state = level.getBlockState(next.pos());
        boolean halfSlab = next.state() != null && Placing.doubleSlab(next.state()) && state.is(next.block())
                && !Placing.doubleSlab(state);
        if (!halfSlab && (state.is(next.block()) || next.block() == Blocks.AIR && state.isAir())) {
            if (next.state() != null && !Placing.matches(next.state(), state)) {
                Placing.adjust(player, next.pos(), next.state());
                state = level.getBlockState(next.pos());
            }
            if (next.state() != null && !Placing.matches(next.state(), state)) {
                misaligned.put(next, next.pos().toShortString() + " wanted " + next.state() + " got " + state);
            }
            already++;
            return done();
        }
        if (next.block() instanceof FlowerPotBlock pot && pot.getPotted() != Blocks.AIR) {
            return pot(player, next, pot.getPotted().asItem(), state);
        }
        if (next.block() != Blocks.AIR && next.block().asItem() == Blocks.AIR.asItem()) {
            return skip("cannot be placed by hand: " + BuiltInRegistries.BLOCK.getKey(next.block()), false);
        }
        if (!halfSlab && !replace && next.block() != Blocks.AIR && !state.canBeReplaced()) {
            return skip("occupied, pass replace true only if the owner wants it replaced", false);
        }
        if (!halfSlab && (clearing != null || !state.canBeReplaced())) {
            return clear(player, next);
        }
        Item needed = next.block().asItem();
        if (!player.gameMode.isCreative() && next.block() != Blocks.AIR && Items.count(player, needed) == 0) {
            return skip("missing item " + Items.id(needed), false);
        }
        if (next != current) {
            current = next;
            attempts = 0;
        }
        if (!climbing && attempts > CLIMB_AFTER && !scaffold.standing()
                && next.pos().getY() - player.getBlockY() >= CLIMB_HEIGHT
                && player.getEyePosition().distanceTo(Vec3.atCenterOf(next.pos())) > REACH) {
            climbing = true;
            attempts = 0;
            walker = null;
            scaffold.reset();
        }
        if (!climbing && attempts++ > PLACEMENT_TICKS) {
            Walker.halt(player);
            current = null;
            return skip("out of reach", true);
        }
        boolean far = player.getEyePosition().distanceTo(Vec3.atCenterOf(next.pos())) > REACH + 0.4;
        boolean tall = next.block() instanceof FenceGateBlock || next.block() instanceof FenceBlock
                || next.block() instanceof WallBlock;
        boolean inside = player.getBoundingBox().intersects(Vec3.atLowerCornerOf(next.pos()),
                Vec3.atLowerCornerOf(next.pos().offset(1, tall ? 2 : 1, 1)));
        if (climbing) {
            Scaffold.State climbed = scaffold.climb(player, next.pos());
            if (climbed == Scaffold.State.WORKING) {
                return null;
            }
            climbing = false;
            if (climbed == Scaffold.State.FAILED) {
                return skip("out of reach", true);
            }
            crossing = next.pos();
            attempts = 0;
            walker = null;
        }
        if (far && scaffold.standing() && !next.pos().equals(crossing)) {
            scaffold.dismantle(player);
            return null;
        }
        if (far && player.gameMode.isCreative() && fly(player, next.pos())) {
            return null;
        }
        if (inside && !far) {
            stepAway(player, next.pos());
            return null;
        }
        if (far) {
            if (walker == null) {
                walker = BreakTask.reaching(next.pos());
            }
            if (walker.tick(player) != Walker.State.FAILED) {
                return null;
            }
            walker = null;
            crossing = null;
            if (next.pos().getY() <= player.getBlockY() + 1) {
                return skip("out of reach", true);
            }
            climbing = true;
            scaffold.reset();
            return null;
        }
        Walker.halt(player);
        if (!halfSlab && next.state() != null && Placing.full(next.state()) > 0 && !waited.contains(next.pos())
                && !fits(player, next)) {
            waited.add(next.pos());
            placedThisPass++;
            return skip("waiting for a neighbor", true);
        }
        return halfSlab ? topUp(player, next) : place(player, next);
    }

    private ToolResult pot(AiPlayer player, Placement next, Item plant, BlockState state) {
        if (!state.is(Blocks.FLOWER_POT)) {
            queue.addFirst(new Placement(next.pos(), Blocks.FLOWER_POT, null));
            return null;
        }
        if (player.gameMode.isCreative() && Items.count(player, plant) == 0) {
            player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(plant));
        }
        if (!Items.hold(player, stack -> !stack.isEmpty() && stack.getItem() == plant)) {
            return skip("missing item " + Items.id(plant), false);
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(next.pos())) > REACH + 0.4) {
            if (player.gameMode.isCreative() && fly(player, next.pos())) {
                return null;
            }
            return skip("out of reach", true);
        }
        Vec3 point = Vec3.atCenterOf(next.pos());
        Actions.face(player, point);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(point, Direction.UP, next.pos(), false));
        if (!player.level().getBlockState(next.pos()).is(next.block())) {
            return skip("could not plant", false);
        }
        placed++;
        placedThisPass++;
        pause = PAUSE_TICKS;
        return done();
    }

    private ToolResult redo(AiPlayer player) {
        ToolResult result = removing.tick(player);
        if (result == null) {
            return null;
        }
        BlockPos broken = removing.target();
        removing = null;
        if (!result.error() && !player.gameMode.isCreative()) {
            collecting = new Pickup(Vec3.atCenterOf(broken), 4);
        }
        if (redoing != null && !result.error()) {
            misaligned.remove(redoing);
            placed--;
            queue.add(redoing);
        }
        return null;
    }

    private static void stepAway(AiPlayer player, BlockPos pos) {
        Vec3 away = player.position().subtract(Vec3.atCenterOf(pos));
        Actions.face(player, player.getEyePosition().add(away.x, 0, away.z == 0 && away.x == 0 ? 1 : away.z));
        player.zza = 0.5F;
        player.setJumping(player.horizontalCollision && player.onGround());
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

    private ToolResult topUp(AiPlayer player, Placement next) {
        Item item = next.block().asItem();
        if (!Items.hold(player, stack -> !stack.isEmpty() && stack.getItem() == item)) {
            return skip("missing item " + Items.id(item), false);
        }
        boolean top = player.level().getBlockState(next.pos()).getValue(BlockStateProperties.SLAB_TYPE)
                == SlabType.TOP;
        Vec3 point = Vec3.atCenterOf(next.pos());
        Actions.face(player, point);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(point, top ? Direction.DOWN : Direction.UP, next.pos(), false));
        if (!Placing.doubleSlab(player.level().getBlockState(next.pos()))) {
            return skip("could not complete double slab", false);
        }
        placed++;
        placedThisPass++;
        pause = PAUSE_TICKS;
        return done();
    }

    private boolean fly(AiPlayer player, BlockPos target) {
        for (BlockPos offset : BlockPos.withinManhattan(BlockPos.ZERO, 4)) {
            BlockPos spot = target.offset(offset.getX(), offset.getY() + 1, offset.getZ());
            if ((offset.getX() != 0 || offset.getZ() != 0 || offset.getY() > 0)
                    && player.level().getBlockState(spot).getCollisionShape(player.level(), spot).isEmpty()
                    && player.level().getBlockState(spot.above())
                    .getCollisionShape(player.level(), spot.above()).isEmpty()) {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.setDeltaMovement(Vec3.ZERO);
                player.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
                walker = null;
                pause = PAUSE_TICKS;
                return true;
            }
        }
        return false;
    }

    private static Direction[] allowed(Placement next) {
        if (next.block() instanceof CeilingHangingSignBlock) {
            return new Direction[]{Direction.UP};
        }
        return next.block().asItem() instanceof StandingAndWallBlockItem item && item.getBlock() == next.block()
                && !(next.block() instanceof LanternBlock) ? new Direction[]{Direction.DOWN} : SUPPORTS;
    }

    private static boolean fits(AiPlayer player, Placement next) {
        Item item = next.block().asItem();
        if (player.gameMode.isCreative() && Items.count(player, item) == 0) {
            player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(item));
        }
        if (!Items.hold(player, stack -> !stack.isEmpty() && stack.getItem() == item)) {
            return true;
        }
        for (Direction direction : allowed(next)) {
            BlockPos support = next.pos().relative(direction);
            Direction face = direction.getOpposite();
            if (!player.level().getBlockState(support).canBeReplaced()) {
                Placing.Aim none = new Placing.Aim(player.getYRot(), player.getXRot(),
                        new BlockHitResult(Vec3.atCenterOf(support), face, support, false), 0);
                if (Placing.aim(player, next.state(), none, support, face).score() >= Placing.full(next.state())) {
                    return true;
                }
            }
        }
        return Placing.alone(player, next.state(), next.pos()) != null;
    }

    private static Direction[] supports(AiPlayer player, Placement next) {
        if (next.state() == null) {
            return allowed(next);
        }
        Map<Direction, Integer> scores = new EnumMap<>(Direction.class);
        for (Direction direction : allowed(next)) {
            BlockPos support = next.pos().relative(direction);
            Direction face = direction.getOpposite();
            if (!player.level().getBlockState(support).canBeReplaced()) {
                Placing.Aim none = new Placing.Aim(player.getYRot(), player.getXRot(),
                        new BlockHitResult(Vec3.atCenterOf(support), face, support, false), 0);
                scores.put(direction, Placing.aim(player, next.state(), none, support, face).score());
            }
        }
        return scores.keySet().stream().sorted(Comparator.comparingInt((Direction direction) ->
                scores.get(direction)).reversed()).toArray(Direction[]::new);
    }

    private ToolResult place(AiPlayer player, Placement next) {
        Item item = next.block().asItem();
        if (player.gameMode.isCreative() && Items.count(player, item) == 0) {
            player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(item, 64));
        }
        if (!Items.hold(player, stack -> !stack.isEmpty() && stack.getItem() == item)) {
            return skip("missing item " + Items.id(item), false);
        }
        boolean wallVariant = next.facing() != null && item instanceof BlockItem blockItem
                && blockItem.getBlock() != next.block();
        boolean faced = next.state() != null && Placing.faced(next.block());
        Placing.Aim alone = next.state() == null || faced || wallVariant || Placing.full(next.state()) == 0
                || leaning(player, next) ? null : Placing.alone(player, next.state(), next.pos());
        if (alone != null) {
            Placing.face(player, alone.yaw(), alone.pitch());
            ToolResult result = use(player, next, alone.hit());
            if (result != null || queue.isEmpty() || queue.getFirst() != next) {
                return null;
            }
        }
        for (Direction direction : wallVariant ? new Direction[]{next.facing().getOpposite()}
                : faced ? Placing.faces(next.state()).toArray(Direction[]::new) : supports(player, next)) {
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
            BlockHitResult hit = new BlockHitResult(point, face, support, false);
            if (faced) {
                Placing.look(player, direction);
            }
            if (next.state() != null && !faced && !wallVariant) {
                Placing.Aim aim = Placing.aim(player, next.state(),
                        new Placing.Aim(player.getYRot(), player.getXRot(), hit, 0), support, face);
                Placing.face(player, aim.yaw(), aim.pitch());
                hit = aim.hit();
            }
            if (allowed(next).length == 1) {
                Placing.face(player, player.getYRot(), allowed(next)[0] == Direction.UP ? -90 : 90);
            }
            ToolResult result = use(player, next, hit);
            if (result != null || queue.isEmpty() || queue.getFirst() != next) {
                return null;
            }
        }
        boolean occupied = !player.level().getEntitiesOfClass(Player.class, new AABB(next.pos()),
                other -> other != player).isEmpty();
        return skip(occupied ? "a player is standing there" : "no support or not placeable", true);
    }

    private static boolean leaning(AiPlayer player, Placement next) {
        for (Direction direction : allowed(next)) {
            BlockPos support = next.pos().relative(direction);
            Direction face = direction.getOpposite();
            if (!player.level().getBlockState(support).canBeReplaced()) {
                Placing.Aim none = new Placing.Aim(player.getYRot(), player.getXRot(),
                        new BlockHitResult(Vec3.atCenterOf(support), face, support, false), 0);
                if (Placing.aim(player, next.state(), none, support, face).score() >= Placing.full(next.state())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean crouching(Placement next) {
        return !(next.block() instanceof CeilingHangingSignBlock) || next.state() != null
                && next.state().getValue(BlockStateProperties.ATTACHED);
    }

    private ToolResult use(AiPlayer player, Placement next, BlockHitResult hit) {
        player.setShiftKeyDown(crouching(next));
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        player.setShiftKeyDown(false);
        BlockState result = player.level().getBlockState(next.pos());
        if (result.is(next.block())) {
            if (next.state() != null && Placing.doubleSlab(next.state()) && !Placing.doubleSlab(result)) {
                return ToolResult.ok("half");
            }
            if (next.state() != null) {
                Placing.adjust(player, next.pos(), next.state());
                result = player.level().getBlockState(next.pos());
            }
            if (next.state() != null && !Placing.matches(next.state(), result)) {
                misaligned.put(next, next.pos().toShortString() + " wanted " + next.state() + " got " + result);
            }
            placed++;
            placedThisPass++;
            pause = PAUSE_TICKS;
            done();
            return ToolResult.ok("placed");
        }
        if (!result.canBeReplaced()) {
            redoing = null;
            removing = new BreakTask(next.pos());
            skip("cannot stand on that support: " + next.pos().toShortString(), false);
            return ToolResult.fail("wrong block");
        }
        return null;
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
            unfinished.add(placement.pos().toShortString());
        }
        (retry ? pending : problems).merge(reason, 1, Integer::sum);
        return null;
    }

    private ToolResult report() {
        pending.forEach((reason, count) -> problems.merge(reason, count, Integer::sum));
        String text = "Placed " + placed + ", already there " + already + ", of " + total
                + (misaligned.isEmpty() ? "" : ". Placed with another orientation: " + misaligned.size() + " "
                        + misaligned.values().stream().limit(4).toList())
                + (problems.isEmpty() ? "" : ". Problems: " + problems)
                + (unfinished.isEmpty() ? "" : ". Unfinished at " + unfinished.stream().limit(8).toList());
        return placed + already >= total ? ToolResult.ok(text) : ToolResult.fail(text);
    }
}
