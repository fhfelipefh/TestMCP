package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.block.LiquidBlock;
import com.fhfelipefh.testmcp.blueprint.Anchor;
import com.fhfelipefh.testmcp.blueprint.Schematic;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public record Site(String name, Schematic schematic, BlockPos corner, int quarters, boolean level) {

    private static final int CLEARANCE = 6;
    private static final int FILL_DEPTH = 4;
    private static final int PORTAL_SCAN = 48;

    public static Site at(Blueprints.Loaded loaded, ServerPlayer owner, Anchor anchor,
                          Map<String, PlaceStore.Place> places, Integer turn, boolean level) {
        BlockPos point = point(loaded.schematic(), owner, anchor, places);
        BlockPos viewer = anchor.kind() == Anchor.Kind.OWNER
                ? owner.blockPosition().relative(owner.getDirection().getOpposite(), 64) : owner.blockPosition();
        int quarters = turn != null ? Math.floorMod(turn, 4)
                : Math.floorMod(toward(point, viewer).get2DDataValue() - front(loaded.schematic()).get2DDataValue(), 4);
        Schematic turned = loaded.schematic().turned(quarters);
        BlockPos corner = point.offset(-turned.sizeX() / 2, 0, -turned.sizeZ() / 2);
        return new Site(loaded.name(), turned, corner, quarters, level);
    }

    public static Site restore(Blueprints.Loaded loaded, BlockPos corner, int quarters, boolean level) {
        return new Site(loaded.name(), loaded.schematic().turned(quarters), corner, quarters, level);
    }

    private static Direction toward(BlockPos from, BlockPos to) {
        int x = to.getX() - from.getX();
        int z = to.getZ() - from.getZ();
        if (Math.abs(x) > Math.abs(z)) {
            return x > 0 ? Direction.EAST : Direction.WEST;
        }
        return z < 0 ? Direction.NORTH : Direction.SOUTH;
    }

    private static Direction front(Schematic schematic) {
        for (Schematic.Voxel voxel : schematic.voxels()) {
            if (Schematic.block(voxel.state()).endsWith("_door")) {
                if (voxel.z() == schematic.sizeZ() - 1) {
                    return Direction.SOUTH;
                }
                if (voxel.z() == 0) {
                    return Direction.NORTH;
                }
                if (voxel.x() == 0) {
                    return Direction.WEST;
                }
                if (voxel.x() == schematic.sizeX() - 1) {
                    return Direction.EAST;
                }
            }
        }
        return Direction.SOUTH;
    }

    private static BlockPos point(Schematic schematic, ServerPlayer owner, Anchor anchor,
                                  Map<String, PlaceStore.Place> places) {
        BlockPos here = owner.blockPosition();
        return switch (anchor.kind()) {
            case OWNER -> here;
            case COORDINATES -> new BlockPos(anchor.x(), anchor.y(), anchor.z());
            case FRONT -> here.relative(owner.getDirection(), anchor.x());
            case BACK -> here.relative(owner.getDirection().getOpposite(), anchor.x());
            case RIGHT -> here.relative(owner.getDirection().getClockWise(), anchor.x());
            case LEFT -> here.relative(owner.getDirection().getCounterClockWise(), anchor.x());
            case NORTH -> here.relative(Direction.NORTH, anchor.x());
            case SOUTH -> here.relative(Direction.SOUTH, anchor.x());
            case EAST -> here.relative(Direction.EAST, anchor.x());
            case WEST -> here.relative(Direction.WEST, anchor.x());
            case PORTAL -> beside(portal(owner), here, Math.max(schematic.sizeX(), schematic.sizeZ()) / 2 + 3);
            case PLACE -> {
                PlaceStore.Place place = places.get(anchor.text());
                if (place == null) {
                    throw new IllegalArgumentException("No saved place named " + anchor.text());
                }
                yield new BlockPos(place.x(), place.y(), place.z());
            }
        };
    }

    private static BlockPos portal(ServerPlayer owner) {
        ServerLevel level = owner.level();
        BlockPos here = owner.blockPosition();
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(here.offset(-PORTAL_SCAN, -24, -PORTAL_SCAN),
                here.offset(PORTAL_SCAN, 24, PORTAL_SCAN))) {
            if (level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.NETHER_PORTAL)
                    && (best == null || pos.distSqr(here) < best.distSqr(here))) {
                best = pos.immutable();
            }
        }
        if (best == null) {
            throw new IllegalArgumentException("No nether portal within " + PORTAL_SCAN + " blocks");
        }
        while (level.getBlockState(best.below()).is(Blocks.NETHER_PORTAL)) {
            best = best.below();
        }
        return best;
    }

    private static BlockPos beside(BlockPos portal, BlockPos toward, int distance) {
        return portal.relative(toward(portal, toward), distance);
    }

    public BlockState turned(BlockState original) {
        return original.rotate(Rotation.values()[quarters]);
    }

    public BlockPos position(Schematic.Voxel voxel) {
        return corner.offset(voxel.x(), voxel.y(), voxel.z());
    }

    public List<BuildTask.Placement> placements() {
        List<BuildTask.Placement> placements = new ArrayList<>();
        for (Schematic.Voxel voxel : schematic.voxels()) {
            Blueprints.state(voxel.state()).filter(state -> !Blueprints.secondHalf(state)
                    && !(state.getBlock() instanceof LiquidBlock)).ifPresent(original -> {
                BlockState state = turned(original);
                Direction facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                        ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : null;
                placements.add(new BuildTask.Placement(position(voxel), state.getBlock(), facing, state));
            });
        }
        return placements;
    }

    public record Earthwork(List<BlockPos> cut, List<BlockPos> fill, Set<String> protectedBlocks) {
    }

    public Earthwork earthwork(ServerLevel world) {
        List<BlockPos> cut = new ArrayList<>();
        List<BlockPos> fill = new ArrayList<>();
        Set<String> kept = new TreeSet<>();
        int height = Math.max(schematic.sizeY(), CLEARANCE);
        for (int x = -1; x <= schematic.sizeX(); x++) {
            for (int z = -1; z <= schematic.sizeZ(); z++) {
                for (int y = height - 1; y >= 0; y--) {
                    BlockPos pos = corner.offset(x, y, z);
                    BlockState state = world.getBlockState(pos);
                    if (state.isAir() || !state.getFluidState().isEmpty()) {
                        continue;
                    }
                    if (state.hasBlockEntity() || state.is(BlockTags.BEDS) || state.is(Blocks.NETHER_PORTAL)
                            || state.is(Blocks.END_PORTAL) || state.getDestroySpeed(world, pos) < 0) {
                        kept.add(BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " at " + pos.toShortString());
                    } else {
                        cut.add(pos);
                    }
                }
                if (x < 0 || z < 0 || x == schematic.sizeX() || z == schematic.sizeZ()) {
                    continue;
                }
                for (int y = -1; y >= -FILL_DEPTH; y--) {
                    BlockPos pos = corner.offset(x, y, z);
                    if (!world.getBlockState(pos).canBeReplaced()) {
                        break;
                    }
                    fill.add(pos);
                }
            }
        }
        return new Earthwork(cut, fill, kept);
    }

    public Task leveling(Earthwork earthwork) {
        List<Task> tasks = new ArrayList<>();
        earthwork.cut().stream().mapToInt(BlockPos::getY).distinct().boxed()
                .sorted((first, second) -> second - first).forEach(y -> tasks.add(new BuildTask(earthwork.cut()
                        .stream().filter(pos -> pos.getY() == y)
                        .map(pos -> new BuildTask.Placement(pos, Blocks.AIR, null)).toList(), true)));
        if (!earthwork.fill().isEmpty()) {
            tasks.add(new BuildTask(earthwork.fill().stream()
                    .map(pos -> new BuildTask.Placement(pos, Blocks.DIRT, null)).toList(), false));
        }
        return new SequenceTask(tasks);
    }
}
