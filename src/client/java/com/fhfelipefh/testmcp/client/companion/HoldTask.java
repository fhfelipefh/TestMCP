package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

public class HoldTask implements Task {

    private static final double REACH = 5.2;

    private final Item item;
    private final Vec3 aim;
    private final int duration;
    private int ticks;
    private boolean aimed;

    public HoldTask(Item item, Vec3 aim, int duration) {
        this.item = item;
        this.aim = aim;
        this.duration = duration;
    }

    @Override
    public String describe() {
        return "holding use, " + ticks + " of " + duration + " ticks";
    }

    @Override
    public void resume() {
        ticks = 0;
        aimed = false;
    }

    private InteractionResult onBlock(AiPlayer player) {
        if (aim == null || player.getEyePosition().distanceTo(aim) > REACH) {
            return InteractionResult.PASS;
        }
        BlockPos pos = BlockPos.containing(aim);
        if (player.level().getBlockState(pos).isAir() || Interactions.explodes(player, pos)) {
            return InteractionResult.PASS;
        }
        Direction face = Direction.getApproximateNearest(player.getEyePosition().subtract(aim));
        return player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(aim, face, pos, false));
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (aim != null) {
            Actions.face(player, aim);
            if (!aimed) {
                aimed = true;
                return null;
            }
        }
        if (ticks == 0) {
            ToolResult missing = Hands.hold(player, item);
            if (missing != null) {
                return missing;
            }
            InteractionResult result = onBlock(player);
            if (!player.isUsingItem()) {
                result = player.gameMode.useItem(player, player.level(), player.getMainHandItem(),
                        InteractionHand.MAIN_HAND);
            }
            if (!result.consumesAction() && !player.isUsingItem()) {
                return ToolResult.fail("That item cannot be used now");
            }
        }
        if (ticks++ < duration && player.isUsingItem()) {
            return null;
        }
        if (player.isUsingItem()) {
            player.releaseUsingItem();
        }
        return ToolResult.ok("Used for " + ticks + " ticks. Holding " + player.getMainHandItem());
    }
}
