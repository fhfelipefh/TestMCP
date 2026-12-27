package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

public class HoldTask implements Task {

    private final Item item;
    private final Vec3 aim;
    private final int duration;
    private int ticks;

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
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (aim != null) {
            Actions.face(player, aim);
        }
        if (ticks == 0) {
            ToolResult missing = Hands.hold(player, item);
            if (missing != null) {
                return missing;
            }
            InteractionResult result = player.gameMode.useItem(player, player.level(), player.getMainHandItem(),
                    InteractionHand.MAIN_HAND);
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
