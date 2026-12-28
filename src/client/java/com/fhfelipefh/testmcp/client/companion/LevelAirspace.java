package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.pilot.Airspace;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public record LevelAirspace(Level level) implements Airspace {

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
        return level.hasChunkAt(pos) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : level.getMinY();
    }

    @Override
    public boolean landable(int x, int z) {
        BlockPos below = new BlockPos(x, surface(x, z) - 1, z);
        BlockState state = level.getBlockState(below);
        return state.getFluidState().isEmpty() && !state.getCollisionShape(level, below).isEmpty()
                && !state.is(BlockTags.LEAVES) && !state.is(Blocks.MAGMA_BLOCK) && !state.is(Blocks.CACTUS);
    }
}
