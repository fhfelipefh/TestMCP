package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.network.FilteredText;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class Hands {

    private static final double REACH = 5.2;

    private Hands() {
    }

    public static ToolResult hold(AiPlayer player, Item item) {
        if (item == null || Items.hold(player, stack -> !stack.isEmpty() && stack.getItem() == item)) {
            return null;
        }
        if (!player.gameMode.isCreative()) {
            return ToolResult.fail("You do not have that item");
        }
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(item, 64));
        return null;
    }

    public static ToolResult useBlock(AiPlayer player, BlockPos pos, Direction face, boolean sneak, Item item) {
        ToolResult missing = hold(player, item);
        if (missing != null) {
            return missing;
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > REACH) {
            return ToolResult.fail("Out of reach, use ai_goto first");
        }
        if (Interactions.explodes(player, pos)) {
            return ToolResult.fail("That explodes in this dimension, I will not use it");
        }
        double out = player.level().getBlockState(pos).getCollisionShape(player.level(), pos).isEmpty() ? 0 : 0.5;
        Vec3 point = Vec3.atCenterOf(pos).add(face.getStepX() * out, face.getStepY() * out, face.getStepZ() * out);
        Actions.face(player, point);
        player.setShiftKeyDown(sneak);
        InteractionResult result = player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(),
                InteractionHand.MAIN_HAND, new BlockHitResult(point, face, pos, false));
        if (!result.consumesAction() && result != InteractionResult.FAIL && !player.getMainHandItem().isEmpty()) {
            result = player.gameMode.useItem(player, player.level(), player.getMainHandItem(),
                    InteractionHand.MAIN_HAND);
        }
        player.setShiftKeyDown(false);
        return done(player, result);
    }

    public static ToolResult useEntity(AiPlayer player, int id, boolean sneak, Item item) {
        ToolResult missing = hold(player, item);
        if (missing != null) {
            return missing;
        }
        Entity target = player.level().getEntity(id);
        if (target == null || target instanceof Player) {
            return ToolResult.fail("No usable entity with that id");
        }
        if (target.getBoundingBox().distanceToSqr(player.getEyePosition()) > REACH * REACH) {
            return ToolResult.fail("Out of reach, use ai_goto first");
        }
        Vec3 center = target.getBoundingBox().getCenter();
        Actions.face(player, center);
        player.setShiftKeyDown(sneak);
        InteractionResult result = player.interactOn(target, InteractionHand.MAIN_HAND,
                center.subtract(target.position()));
        player.setShiftKeyDown(false);
        return done(player, result);
    }

    public static ToolResult leave(AiPlayer player) {
        if (player.isSleeping()) {
            player.stopSleepInBed(true, true);
            return ToolResult.ok("Got up");
        }
        if (player.isPassenger()) {
            player.stopRiding();
            return ToolResult.ok("Dismounted");
        }
        return ToolResult.fail("Not riding or sleeping");
    }

    public static ToolResult sign(AiPlayer player, BlockPos pos, List<String> lines) {
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > REACH) {
            return ToolResult.fail("Out of reach, use ai_goto first");
        }
        if (!(player.level().getBlockEntity(pos) instanceof SignBlockEntity sign)) {
            return ToolResult.fail("No sign there");
        }
        List<FilteredText> text = new ArrayList<>();
        for (int line = 0; line < 4; line++) {
            text.add(FilteredText.passThrough(line < lines.size() ? lines.get(line) : ""));
        }
        sign.setAllowedPlayerEditor(player.getUUID());
        sign.updateSignText(player, sign.getSlotPlayerIsFacing(player), text);
        return ToolResult.ok("Sign written");
    }

    private static ToolResult done(AiPlayer player, InteractionResult result) {
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        if (player.containerMenu != player.inventoryMenu) {
            return ToolResult.ok("Opened a menu, use ai_menu");
        }
        return result.consumesAction() ? ToolResult.ok("Used") : ToolResult.fail("Nothing happened");
    }
}
