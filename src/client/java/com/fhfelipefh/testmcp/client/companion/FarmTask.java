package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.FluidTags;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

public class FarmTask implements Task {

    private static final int RADIUS = 16;
    private static final int HEIGHT = 3;
    private static final double REACH = 4.3;
    private static final double DROPS = 4.0;
    private static final int HYDRATION = 4;

    private final Set<BlockPos> skipped = new HashSet<>();
    private BlockPos spot;
    private Walker walker;
    private BreakTask breaking;
    private Pickup pickup;
    private int harvested;
    private int planted;
    private int tilled;

    @Override
    public String describe() {
        return "farming, harvested " + harvested + ", tilled " + tilled + ", planted " + planted;
    }

    @Override
    public void resume() {
        walker = null;
        if (breaking != null) {
            breaking.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (breaking != null) {
            ToolResult broken = breaking.tick(player);
            if (broken != null) {
                if (broken.error()) {
                    skipped.add(spot);
                } else {
                    harvested++;
                    pickup = new Pickup(Vec3.atCenterOf(spot), DROPS);
                }
                breaking = null;
                spot = null;
            }
            return null;
        }
        if (pickup != null) {
            if (pickup.tick(player)) {
                pickup = null;
            }
            return null;
        }
        if (spot == null) {
            spot = nearest(player);
            walker = null;
            if (spot == null) {
                return ToolResult.ok("Harvested " + harvested + ", tilled " + tilled + ", planted " + planted + ". Inventory: "
                        + Items.contents(player));
            }
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(spot)) > REACH) {
            if (walker == null) {
                walker = BreakTask.reaching(spot);
            }
            if (walker.tick(player) == Walker.State.FAILED) {
                skipped.add(spot);
                spot = null;
            }
            return null;
        }
        Walker.halt(player);
        if (ripe(player, spot)) {
            breaking = new BreakTask(spot);
            return null;
        }
        if (tillable(player, spot) && Items.hold(player, FarmTask::hoe)) {
            if (Interactions.use(player, spot, player.getMainHandItem().getItem()).error()) {
                skipped.add(spot);
                spot = null;
            } else {
                tilled++;
            }
            return null;
        }
        if (Items.hold(player, FarmTask::seed)) {
            ToolResult used = Interactions.use(player, spot, player.getMainHandItem().getItem());
            if (used.error()) {
                skipped.add(spot);
            } else {
                planted++;
            }
        }
        spot = null;
        return null;
    }

    private static boolean seed(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof CropBlock;
    }

    private static boolean hoe(ItemStack stack) {
        return !stack.isEmpty() && stack.typeHolder().is(ItemTags.HOES);
    }

    private static boolean tillable(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        if (!state.is(Blocks.DIRT) && !state.is(Blocks.GRASS_BLOCK) || !player.level().getBlockState(pos.above()).isAir()) {
            return false;
        }
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-HYDRATION, 0, -HYDRATION),
                pos.offset(HYDRATION, 0, HYDRATION))) {
            if (player.level().getFluidState(near).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    private static boolean ripe(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    private BlockPos nearest(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        boolean seeds = false;
        boolean hoes = false;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            seeds |= seed(player.getInventory().getItem(slot));
            hoes |= hoe(player.getInventory().getItem(slot));
        }
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RADIUS, -HEIGHT, -RADIUS),
                origin.offset(RADIUS, HEIGHT, RADIUS))) {
            if (skipped.contains(pos) || !player.level().hasChunkAt(pos)
                    || best != null && pos.distSqr(origin) >= best.distSqr(origin)) {
                continue;
            }
            boolean empty = seeds && player.level().getBlockState(pos).getBlock() instanceof FarmlandBlock
                    && player.level().getBlockState(pos.above()).isAir();
            if (ripe(player, pos) || empty || seeds && hoes && tillable(player, pos)) {
                best = pos.immutable();
            }
        }
        return best;
    }
}
