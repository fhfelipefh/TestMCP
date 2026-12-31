package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;

final class Gates {

    private Gates() {
    }

    static boolean open(AiPlayer player, BlockPos gate) {
        BlockState state = player.level().getBlockState(gate);
        return state.getBlock() instanceof FenceGateBlock && state.getValue(FenceGateBlock.OPEN);
    }

    static void set(AiPlayer player, Paddock pen, boolean wanted) {
        set(player, pen.gate(), wanted);
        set(player, pen.second(), wanted);
    }

    private static void set(AiPlayer player, BlockPos gate, boolean wanted) {
        if (player.level().getBlockState(gate).getBlock() instanceof FenceGateBlock && open(player, gate) != wanted) {
            Items.hold(player, ItemStack::isEmpty);
            Interactions.use(player, gate, null);
        }
    }

    static Walker to(BlockPos target, double near) {
        Cell aim = new Cell(target.getX(), target.getY(), target.getZ());
        return new Walker(cell -> cell.distance(aim) <= near, aim);
    }
}
