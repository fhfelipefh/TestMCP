package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.client.control.InputController;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.security.Consent;
import com.google.gson.JsonObject;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.component.SwingAnimation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public final class ActionTools {

    private static final int MAX_TICKS = 600;

    private ActionTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        Tools.inWorld(runtime, "move", "Hold movement keys (forward, back, left, right, jump, sprint, sneak) for ticks",
                ToolSpec.schema("forward:boolean", "back:boolean", "left:boolean", "right:boolean", "jump:boolean",
                        "sprint:boolean", "sneak:boolean", "ticks:integer"), true, Consent.NONE,
                (minecraft, arguments) -> move(runtime, minecraft, arguments));
        Tools.inWorld(runtime, "walk_to", "Walk in a straight line to x z, jumping over one-block steps",
                ToolSpec.schema("x!:number", "z!:number", "sprint:boolean", "timeout_ticks:integer"), true,
                Consent.NONE, (minecraft, arguments) -> runtime.input().walkTo(
                        Tools.number(arguments, "x", 0), Tools.number(arguments, "z", 0),
                        Math.clamp(Tools.integer(arguments, "timeout_ticks", 200), 1, 1000),
                        Tools.flag(arguments, "sprint")));
        Tools.inWorld(runtime, "look", "Set yaw and pitch, or look at x y z",
                ToolSpec.schema("yaw:number", "pitch:number", "x:number", "y:number", "z:number"), true, Consent.NONE,
                (minecraft, arguments) -> look(minecraft, arguments));
        Tools.inWorld(runtime, "stop", "Release every held key and cancel the running action", ToolSpec.schema(),
                true, Consent.NONE, (minecraft, arguments) -> {
                    runtime.input().cancel("Stopped by the agent");
                    return Tools.ok("Stopped");
                });
        Tools.inWorld(runtime, "mine", "Break the block at x y z if it is within reach and visible",
                ToolSpec.schema("x!:integer", "y!:integer", "z!:integer", "timeout_ticks:integer"), true,
                Consent.NONE, (minecraft, arguments) -> runtime.input().mine(
                        new BlockPos(Tools.integer(arguments, "x", 0), Tools.integer(arguments, "y", 0),
                                Tools.integer(arguments, "z", 0)),
                        Math.clamp(Tools.integer(arguments, "timeout_ticks", 200), 1, 1000)));
        Tools.inWorld(runtime, "attack", "Attack the entity in the crosshair", ToolSpec.schema(), true, Consent.NONE,
                (minecraft, arguments) -> attack(minecraft));
        Tools.inWorld(runtime, "use", "Right click: interact with the targeted entity or block, or use the held item",
                ToolSpec.schema(), true, Consent.NONE, (minecraft, arguments) -> use(minecraft));
        Tools.inWorld(runtime, "select_hotbar", "Select hotbar slot 0-8", ToolSpec.schema("slot!:integer"), true,
                Consent.NONE, (minecraft, arguments) -> {
                    int slot = Tools.integer(arguments, "slot", -1);
                    if (slot < 0 || slot > 8) {
                        return Tools.fail("Slot must be 0-8");
                    }
                    minecraft.player.getInventory().setSelectedSlot(slot);
                    return Tools.ok("Selected " + slot);
                });
        Tools.inWorld(runtime, "drop_item", "Drop one item, or the whole stack, from the selected slot",
                ToolSpec.schema("all:boolean"), true, Consent.NONE, (minecraft, arguments) -> {
                    minecraft.gameMode.dropItem(minecraft.player, Tools.flag(arguments, "all"));
                    return Tools.ok("Dropped");
                });
        Tools.inWorld(runtime, "open_inventory", "Open the inventory screen", ToolSpec.schema(), true, Consent.NONE,
                (minecraft, arguments) -> {
                    minecraft.gui.setScreen(new InventoryScreen(minecraft.player));
                    return Tools.ok("Inventory open");
                });
        Tools.inWorld(runtime, "click_slot",
                "Click a slot of the open menu. mode: pickup, quick_move, swap, throw, pickup_all",
                ToolSpec.schema("slot!:integer", "button:integer", "mode:string"), true, Consent.NONE,
                (minecraft, arguments) -> clickSlot(minecraft, arguments));
        Tools.inWorld(runtime, "respawn", "Respawn after death", ToolSpec.schema(), true, Consent.NONE,
                (minecraft, arguments) -> {
                    if (minecraft.player.isAlive()) {
                        return Tools.fail("The player is alive");
                    }
                    minecraft.player.respawn();
                    return Tools.ok("Respawning");
                });
    }

    private static CompletableFuture<ToolResult> move(TestMcpRuntime runtime, Minecraft minecraft,
                                                     JsonObject arguments) {
        List<KeyMapping> keys = new ArrayList<>();
        String[] names = {"forward", "back", "left", "right", "jump", "sprint", "sneak"};
        KeyMapping[] mappings = {minecraft.options.keyUp, minecraft.options.keyDown, minecraft.options.keyLeft,
                minecraft.options.keyRight, minecraft.options.keyJump, minecraft.options.keySprint,
                minecraft.options.keyShift};
        for (int i = 0; i < names.length; i++) {
            if (Tools.flag(arguments, names[i])) {
                keys.add(mappings[i]);
            }
        }
        if (minecraft.gui.screen() != null) {
            return Tools.fail("Close the open screen first");
        }
        return runtime.input().hold(keys, Math.clamp(Tools.integer(arguments, "ticks", 20), 1, MAX_TICKS));
    }

    private static CompletableFuture<ToolResult> look(Minecraft minecraft, JsonObject arguments) {
        if (arguments.has("x") && arguments.has("y") && arguments.has("z")) {
            InputController.lookAt(minecraft.player, new Vec3(Tools.number(arguments, "x", 0),
                    Tools.number(arguments, "y", 0), Tools.number(arguments, "z", 0)));
        } else {
            minecraft.player.setYRot((float) Tools.number(arguments, "yaw", minecraft.player.getYRot()));
            minecraft.player.setXRot((float) Math.clamp(
                    Tools.number(arguments, "pitch", minecraft.player.getXRot()), -90, 90));
        }
        return Tools.ok("yaw " + minecraft.player.getYRot() + " pitch " + minecraft.player.getXRot());
    }

    private static CompletableFuture<ToolResult> attack(Minecraft minecraft) {
        if (minecraft.gui.screen() != null) {
            return Tools.fail("Close the open screen first");
        }
        if (!(minecraft.hitResult instanceof EntityHitResult entity)) {
            return Tools.fail("No entity in the crosshair");
        }
        minecraft.gameMode.attack(minecraft.player, entity.getEntity());
        minecraft.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
        return Tools.ok("Attacked");
    }

    private static CompletableFuture<ToolResult> use(Minecraft minecraft) {
        if (minecraft.gui.screen() != null) {
            return Tools.fail("Close the open screen first");
        }
        InteractionHand hand = InteractionHand.MAIN_HAND;
        HitResult hit = minecraft.hitResult;
        InteractionResult result = InteractionResult.PASS;
        if (hit instanceof EntityHitResult entity) {
            result = minecraft.gameMode.interact(minecraft.player, entity.getEntity(), entity, hand);
        } else if (hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
            result = minecraft.gameMode.useItemOn(minecraft.player, hand, block);
        }
        if (!result.consumesAction()) {
            result = minecraft.gameMode.useItem(minecraft.player, hand);
        }
        minecraft.player.swing(hand, SwingAnimation.DEFAULT, false);
        return Tools.ok(result.consumesAction() ? "Used" : "Nothing happened");
    }

    private static CompletableFuture<ToolResult> clickSlot(Minecraft minecraft, JsonObject arguments) {
        ContainerInput mode = ContainerInput.valueOf(
                (arguments.has("mode") ? Tools.text(arguments, "mode") : "pickup").toUpperCase(Locale.ROOT));
        int slot = Tools.integer(arguments, "slot", -1);
        if (slot < 0 || slot >= minecraft.player.containerMenu.slots.size()) {
            return Tools.fail("Slot does not exist in the open menu");
        }
        minecraft.gameMode.handleContainerInput(minecraft.player.containerMenu.containerId, slot,
                Tools.integer(arguments, "button", 0), mode, minecraft.player);
        return Tools.ok("Clicked slot " + slot);
    }
}
