package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.pilot.LaunchShaft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

public record LevelCeiling(Level level) implements LaunchShaft.Ceiling {

    @Override
    public LaunchShaft.Rock at(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!level.hasChunkAt(pos)) {
            return LaunchShaft.Rock.KEPT;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.getFluidState().isEmpty() || state.getBlock() instanceof FallingBlock) {
            return LaunchShaft.Rock.FLOWING;
        }
        if (state.getCollisionShape(level, pos).isEmpty()) {
            return LaunchShaft.Rock.OPEN;
        }
        return natural(state) ? LaunchShaft.Rock.NATURAL : LaunchShaft.Rock.KEPT;
    }

    private static boolean natural(BlockState state) {
        if (state.getBlock() instanceof LeavesBlock) {
            return !state.getValue(LeavesBlock.PERSISTENT);
        }
        return state.is(BlockTags.BASE_STONE_NETHER) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.NYLIUM) || state.is(BlockTags.WART_BLOCKS) || state.is(BlockTags.DIRT)
                || state.is(Blocks.BLACKSTONE) || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.GLOWSTONE)
                || state.is(Blocks.NETHER_QUARTZ_ORE) || state.is(Blocks.NETHER_GOLD_ORE);
    }
}
