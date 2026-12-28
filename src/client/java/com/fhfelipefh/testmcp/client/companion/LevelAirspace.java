package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.pilot.Airspace;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public record LevelAirspace(Level level, int from) implements Airspace {

    private static final int OPEN_CLEARANCE = 14;
    private static final int ROOFED_CLEARANCE = 6;

    @Override
    public boolean roofed() {
        return level.dimensionType().hasCeiling();
    }

    @Override
    public int bottom() {
        return level.getMinY();
    }

    @Override
    public int clearance() {
        return roofed() ? ROOFED_CLEARANCE : OPEN_CLEARANCE;
    }

    @Override
    public boolean solid(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!level.hasChunkAt(pos)) {
            return true;
        }
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().is(FluidTags.LAVA) || !state.getCollisionShape(level, pos).isEmpty();
    }

    @Override
    public int surface(int x, int z) {
        BlockPos pos = new BlockPos(x, level.getMinY(), z);
        if (!level.hasChunkAt(pos)) {
            return level.getMinY();
        }
        return roofed() ? floorUnder(x, z) : level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    private int floorUnder(int x, int z) {
        if (solid(x, from, z)) {
            return level.getMinY();
        }
        int y = from;
        while (y > level.getMinY() && !solid(x, y - 1, z)) {
            y--;
        }
        return y;
    }

    @Override
    public boolean landable(int x, int z) {
        BlockPos below = new BlockPos(x, surface(x, z) - 1, z);
        BlockState state = level.getBlockState(below);
        return state.getFluidState().isEmpty() && !state.getCollisionShape(level, below).isEmpty()
                && !state.is(BlockTags.LEAVES) && !state.is(Blocks.MAGMA_BLOCK) && !state.is(Blocks.CACTUS);
    }
}
