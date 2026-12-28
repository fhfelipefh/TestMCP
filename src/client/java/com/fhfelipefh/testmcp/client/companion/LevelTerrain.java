package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.path.Terrain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

public record LevelTerrain(Level level) implements Terrain {

    private static final double STEPPABLE = 0.5;
    private static final int DEPTH = 4;

    @Override
    public boolean open(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (level.getBlockState(pos.below()).is(Blocks.MAGMA_BLOCK)) {
            return false;
        }
        if (state.getFluidState().is(FluidTags.LAVA) || state.is(BlockTags.FIRE) || state.is(Blocks.CACTUS)) {
            return false;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (lavaAt(pos.relative(side))) {
                return false;
            }
        }
        if (state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.CLIMBABLE)) {
            return true;
        }
        VoxelShape shape = state.getCollisionShape(level, pos);
        return shape.isEmpty() || shape.bounds().maxY <= STEPPABLE;
    }

    private boolean lavaAt(BlockPos side) {
        for (int depth = 0; depth <= DEPTH; depth++) {
            BlockPos pos = side.below(depth);
            if (level.getFluidState(pos).is(FluidTags.LAVA)) {
                return true;
            }
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return false;
            }
        }
        return false;
    }

    @Override
    public boolean floor(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return !shape.isEmpty() && shape.bounds().maxY <= 1.0;
    }

    @Override
    public boolean climbable(int x, int y, int z) {
        return level.getBlockState(new BlockPos(x, y, z)).is(BlockTags.CLIMBABLE);
    }

    public boolean lava(int x, int y, int z) {
        return level.getFluidState(new BlockPos(x, y, z)).is(FluidTags.LAVA);
    }

    public boolean vacant(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        return level.hasChunkAt(pos) && !lava(x, y, z)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    @Override
    public boolean water(int x, int y, int z) {
        return level.getFluidState(new BlockPos(x, y, z)).is(FluidTags.WATER);
    }
}
