package com.fhfelipefh.testmcp.client.control;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

public class InputController {

    private Function<Minecraft, ToolResult> task;
    private CompletableFuture<ToolResult> future;
    private Runnable release = () -> {
    };

    public boolean busy() {
        return task != null;
    }

    public CompletableFuture<ToolResult> hold(List<KeyMapping> keys, int ticks) {
        int[] remaining = {ticks};
        return start(minecraft -> {
            if (remaining[0]-- <= 0) {
                return ToolResult.ok(position(minecraft.player));
            }
            keys.forEach(key -> key.setDown(true));
            return null;
        }, () -> keys.forEach(key -> key.setDown(false)));
    }

    public CompletableFuture<ToolResult> walkTo(double x, double z, int timeoutTicks, boolean sprint) {
        int[] elapsed = {0};
        Route route = new Route(x, z);
        Minecraft client = Minecraft.getInstance();
        return start(minecraft -> {
            LocalPlayer player = minecraft.player;
            double dx = x - player.getX();
            double dz = z - player.getZ();
            if (dx * dx + dz * dz < 0.49) {
                return ToolResult.ok("Arrived at " + position(player));
            }
            if (elapsed[0]++ >= timeoutTicks) {
                return ToolResult.fail("Did not arrive, stopped at " + position(player));
            }
            Vec3 next = route.next(minecraft.level, player);
            if (next == null) {
                return ToolResult.fail("No path, stopped at " + position(player));
            }
            double stepX = next.x - player.getX();
            double stepZ = next.z - player.getZ();
            player.setYRot((float) Math.toDegrees(Math.atan2(-stepX, stepZ)));
            minecraft.options.keyUp.setDown(true);
            minecraft.options.keySprint.setDown(sprint);
            minecraft.options.keyJump.setDown(next.y - player.getY() > 0.6 && Math.hypot(stepX, stepZ) < 1.4
                    || player.horizontalCollision && player.onGround() || player.isInWater());
            return null;
        }, () -> {
            client.options.keyUp.setDown(false);
            client.options.keySprint.setDown(false);
            client.options.keyJump.setDown(false);
        });
    }

    public CompletableFuture<ToolResult> mine(BlockPos target, int timeoutTicks) {
        int[] elapsed = {0};
        Minecraft client = Minecraft.getInstance();
        return start(minecraft -> {
            if (minecraft.level.getBlockState(target).isAir()) {
                return ToolResult.ok("Block broken");
            }
            LocalPlayer player = minecraft.player;
            Vec3 center = Vec3.atCenterOf(target);
            double reach = player.blockInteractionRange() + 1;
            if (player.getEyePosition().distanceToSqr(center) > reach * reach) {
                return ToolResult.fail("Block out of reach");
            }
            lookAt(player, center);
            HitResult hit = player.pick(reach, 1.0F, false);
            if (!(hit instanceof BlockHitResult block) || !block.getBlockPos().equals(target)) {
                return ToolResult.fail("Block is not in line of sight");
            }
            if (elapsed[0]++ >= timeoutTicks) {
                return ToolResult.fail("Block did not break in time");
            }
            Direction face = block.getDirection();
            if (elapsed[0] == 1) {
                minecraft.gameMode.startDestroyBlock(target, face);
            } else {
                minecraft.gameMode.continueDestroyBlock(target, face);
            }
            minecraft.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
            return null;
        }, () -> {
            if (client.gameMode != null) {
                client.gameMode.stopDestroyBlock();
            }
        });
    }

    public static void lookAt(LocalPlayer player, Vec3 target) {
        Vec3 delta = target.subtract(player.getEyePosition());
        player.setYRot((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
        player.setXRot((float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z))));
    }

    private static String position(LocalPlayer player) {
        return Math.round(player.getX() * 10) / 10.0 + " " + Math.round(player.getY() * 10) / 10.0 + " "
                + Math.round(player.getZ() * 10) / 10.0;
    }

    private CompletableFuture<ToolResult> start(Function<Minecraft, ToolResult> next, Runnable onEnd) {
        cancel("Replaced by a new action");
        task = next;
        release = onEnd;
        future = new CompletableFuture<>();
        return future;
    }

    public void tick(Minecraft minecraft) {
        if (task == null) {
            return;
        }
        if (minecraft.player == null || minecraft.level == null) {
            cancel("Left the world");
            return;
        }
        ToolResult result = task.apply(minecraft);
        if (result != null) {
            finish(result);
        }
    }

    public void cancel(String reason) {
        if (task != null) {
            finish(ToolResult.fail(reason));
        }
    }

    private void finish(ToolResult result) {
        CompletableFuture<ToolResult> done = future;
        release.run();
        task = null;
        future = null;
        done.complete(result);
    }
}
