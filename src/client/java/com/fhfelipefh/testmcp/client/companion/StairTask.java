package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class StairTask implements Task {

    private static final int STEP_TICKS = 60;
    private static final int TORCH_EVERY = 8;
    private static final int MOST_STEPS = 600;
    private static final int FLIGHT = 2;
    private static final int MOST_PLUGS = 80;
    private static final int ARRIVED = 2;
    private static final double NEAR_OWNER = 8;
    private static final int SEARCH_CHUNKS = 100;

    private static final String MINE = "mine";

    private final boolean spiral;
    private final boolean mine;
    private BlockPos goal;
    private Walker coming;
    private boolean started;
    private final Set<BlockPos> visited = new HashSet<>();
    private Task digging;
    private BlockPos into;
    private Direction heading;
    private int steps;
    private int plugs;
    private int ticks;

    public StairTask(String to, BlockPos point, boolean spiral) {
        this.mine = MINE.equals(to);
        this.goal = point;
        this.spiral = spiral;
    }

    @Override
    public String describe() {
        return (spiral ? "digging a spiral stair " : "digging a stair ")
                + (mine ? "to the nearest mine " : "") + (goal == null ? "down to bedrock" : "to " + goal.toShortString()) + ", " + steps + " steps";
    }

    @Override
    public void resume() {
        digging = null;
        into = null;
        coming = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (digging != null) {
            ToolResult result = digging.tick(player);
            if (result != null) {
                digging = null;
                if (result.error()) {
                    return ToolResult.fail("Stopped after " + steps + " steps. " + result.text());
                }
            }
            return null;
        }
        if (into != null) {
            return walk(player);
        }
        if (!started) {
            return start(player);
        }
        if (!player.onGround()) {
            return null;
        }
        if (!player.gameMode.isCreative()
                && !Items.hold(player, stack -> stack.typeHolder().is(ItemTags.PICKAXES))) {
            return ToolResult.fail("I need a pickaxe to dig a stair");
        }
        return next(player);
    }

    private ToolResult start(AiPlayer player) {
        ServerPlayer owner = Companion.owner(player.level().getServer());
        if (owner != null && owner.level() == player.level() && player.distanceTo(owner) > NEAR_OWNER) {
            if (coming == null) {
                Cell home = new Cell(owner.getBlockX(), owner.getBlockY(), owner.getBlockZ());
                coming = new Walker(cell -> cell.distance(home) <= NEAR_OWNER / 2, home);
            }
            Walker.State state = coming.tick(player);
            if (state == Walker.State.MOVING) {
                return null;
            }
            Walker.halt(player);
        }
        if (mine) {
            goal = mineshaft(player.level(), player.blockPosition());
            if (goal == null) {
                return ToolResult.fail("I found no mineshaft nearby");
            }
        }
        started = true;
        return null;
    }

    private static BlockPos mineshaft(ServerLevel level, BlockPos from) {
        BlockPos found = level.findNearestMapStructure(StructureTags.MINESHAFT, from, SEARCH_CHUNKS, false);
        if (found == null) {
            return null;
        }
        ChunkAccess chunk = level.getChunk(found.getX() >> 4, found.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS);
        return chunk.getAllStarts().values().stream()
                .filter(start -> start.isValid() && level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                        .wrapAsHolder(start.getStructure()).is(StructureTags.MINESHAFT))
                .map(start -> start.getPieces().getFirst().getBoundingBox().getCenter())
                .findFirst().orElse(null);
    }

    private ToolResult next(AiPlayer player) {
        BlockPos feet = player.blockPosition();
        if (goal != null && Math.abs(goal.getX() - feet.getX()) + Math.abs(goal.getZ() - feet.getZ()) <= ARRIVED
                && Math.abs(goal.getY() - feet.getY()) <= ARRIVED) {
            return ToolResult.ok("Dug " + steps + " steps and reached " + feet.toShortString());
        }
        if (steps >= MOST_STEPS) {
            return ToolResult.fail("Dug " + MOST_STEPS + " steps and did not get there");
        }
        int wanted = goal == null ? -1 : Integer.signum(goal.getY() - feet.getY());
        visited.add(feet);
        String blocked = "no way forward";
        List<BlockPos> wet = new ArrayList<>();
        for (int rise : wanted == 0 ? new int[]{0} : new int[]{wanted, 0}) {
        for (Direction side : sides(feet)) {
            BlockPos next = feet.relative(side).above(rise);
            if (visited.contains(next)) {
                continue;
            }
            List<BlockPos> clear = new ArrayList<>(List.of(next.above(), next));
            if (rise < 0) {
                clear.addFirst(next.above(2));
            } else if (rise > 0) {
                clear.addFirst(feet.above(2));
            }
            if (bedrock(player, clear) || goal == null && bedrock(player, List.of(next.below()))
                    && next.getY() < player.level().getMinY() + 2) {
                return ToolResult.ok("Dug " + steps + " steps down to bedrock at " + feet.toShortString());
            }
            if (lava(player, clear) || lava(player, List.of(next.below()))) {
                blocked = "lava or water ahead";
                wet.addAll(fluids(player, clear));
                wet.addAll(fluids(player, List.of(next.below())));
                continue;
            }
            if (!solid(player, next.below()) && !support(player, next.below(), feet.below(), side)) {
                blocked = "a hole ahead and no block to cover it";
                continue;
            }
            List<Task> blocks = new ArrayList<>();
            for (BlockPos pos : clear) {
                if (solid(player, pos)) {
                    blocks.add(new BreakTask(pos));
                }
            }
            heading = side;
            into = next;
            ticks = 0;
            digging = blocks.isEmpty() ? null : new SequenceTask(blocks);
            return null;
        }
        }
        if (plugs++ < MOST_PLUGS && plug(player, wet)) {
            return null;
        }
        return ToolResult.fail("Stopped after " + steps + " steps at " + feet.toShortString() + ": " + blocked);
    }

    private static List<BlockPos> fluids(AiPlayer player, List<BlockPos> cells) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos cell : cells) {
            if (!player.level().getFluidState(cell).isEmpty()) {
                found.add(cell);
            }
            for (Direction face : Direction.values()) {
                if (face != Direction.DOWN && !player.level().getFluidState(cell.relative(face)).isEmpty()) {
                    found.add(cell.relative(face));
                }
            }
        }
        return found;
    }

    private static boolean plug(AiPlayer player, List<BlockPos> wet) {
        Item material = Perch.material(player);
        if (material == null || !Items.hold(player, stack -> stack.getItem() == material)) {
            return false;
        }
        boolean placed = false;
        for (BlockPos spot : wet) {
            placed |= !player.level().getFluidState(spot).isEmpty() && attach(player, spot);
        }
        return placed;
    }

    private List<Direction> sides(BlockPos feet) {
        Direction straight = heading == null ? Direction.NORTH : heading;
        if (spiral) {
            Direction turned = steps > 0 && steps % FLIGHT == 0 ? straight.getClockWise() : straight;
            return List.of(turned, turned.getClockWise(), turned.getCounterClockWise(), turned.getOpposite());
        }
        if (goal == null) {
            return List.of(straight, straight.getClockWise(), straight.getCounterClockWise(), straight.getOpposite());
        }
        int dx = goal.getX() - feet.getX();
        int dz = goal.getZ() - feet.getZ();
        Direction east = dx >= 0 ? Direction.EAST : Direction.WEST;
        Direction south = dz >= 0 ? Direction.SOUTH : Direction.NORTH;
        Direction first = Math.abs(dx) >= Math.abs(dz) ? east : south;
        Direction second = first == east ? south : east;
        return List.of(first, second, second.getOpposite(), first.getOpposite());
    }

    private ToolResult walk(AiPlayer player) {
        double dx = into.getX() + 0.5 - player.getX();
        double dz = into.getZ() + 0.5 - player.getZ();
        if (Math.hypot(dx, dz) < 0.25 && player.onGround()) {
            Walker.halt(player);
            into = null;
            steps++;
            light(player);
            return null;
        }
        if (ticks++ > STEP_TICKS) {
            Walker.halt(player);
            return ToolResult.fail("Stuck after " + steps + " steps at " + player.blockPosition().toShortString());
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.zza = Math.hypot(dx, dz) < 0.25 ? 0.0F : 0.6F;
        player.setJumping(into.getY() > player.getY() + 0.5 && player.onGround());
        return null;
    }

    private void light(AiPlayer player) {
        if (steps % TORCH_EVERY == 0 && Items.hold(player, stack -> stack.getItem() == Blocks.TORCH.asItem())) {
            use(player, player.blockPosition().below(), Direction.UP);
        }
    }

    private static boolean support(AiPlayer player, BlockPos spot, BlockPos against, Direction face) {
        Item material = Perch.material(player);
        if (material == null || !Items.hold(player, stack -> stack.getItem() == material)) {
            return false;
        }
        if (!attach(player, spot)) {
            use(player, against, face);
            attach(player, spot);
        }
        return solid(player, spot);
    }

    private static boolean attach(AiPlayer player, BlockPos spot) {
        for (Direction side : Direction.values()) {
            BlockPos neighbour = spot.relative(side);
            if (solid(player, neighbour)) {
                use(player, neighbour, side.getOpposite());
                return solid(player, spot);
            }
        }
        return false;
    }

    private static void use(AiPlayer player, BlockPos against, Direction face) {
        Vec3 point = Vec3.atCenterOf(against).add(face.getStepX() * 0.5, face.getStepY() * 0.5,
                face.getStepZ() * 0.5);
        Actions.face(player, point);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(point, face, against, false));
    }

    private static boolean lava(AiPlayer player, List<BlockPos> cells) {
        return cells.stream().anyMatch(cell -> {
            if (!player.level().getFluidState(cell).isEmpty()) {
                return true;
            }
            for (Direction face : Direction.values()) {
                if (player.level().getFluidState(cell.relative(face)).is(FluidTags.LAVA)
                        || face != Direction.DOWN && !player.level().getFluidState(cell.relative(face)).isEmpty()) {
                    return true;
                }
            }
            return false;
        });
    }

    private static boolean bedrock(AiPlayer player, List<BlockPos> cells) {
        return cells.stream().anyMatch(cell -> player.level().getBlockState(cell).is(Blocks.BEDROCK));
    }

    private static boolean solid(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        return !state.getCollisionShape(player.level(), pos).isEmpty();
    }
}
