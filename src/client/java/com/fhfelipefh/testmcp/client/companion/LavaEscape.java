package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class LavaEscape {

    private static final int REACH = 16;
    private static final int GIVE_UP = 200;
    private static final int CLEAR = 10;
    private static final int THRUST = 10;
    private static final float CLIMB = -65.0F;
    private static final float SKIM = -20.0F;
    private static final int HEADROOM = 16;

    private BlockPos refuge;
    private int left;
    private int thrust;

    public boolean active(AiPlayer player) {
        if (player.isInLava()) {
            left = GIVE_UP;
        } else if (player.onGround()) {
            left = 0;
        } else if (left > 0) {
            left = player.isFallFlying() ? Math.min(left, CLEAR) - 1 : left - 1;
        }
        if (left == 0) {
            if (refuge != null) {
                player.zza = 0.0F;
                player.setJumping(false);
            }
            refuge = null;
            thrust = 0;
        }
        return left > 0;
    }

    public void apply(AiPlayer player) {
        player.setShiftKeyDown(false);
        player.setSprinting(false);
        player.setJumping(true);
        if (refuge == null || !shore(player.level(), refuge)) {
            refuge = nearest(player);
        }
        if (refuge != null) {
            face(player, Vec3.atBottomCenterOf(refuge));
            player.zza = 1.0F;
        }
        if (!FireWard.drinking(player)) {
            fly(player);
        }
    }

    private void fly(AiPlayer player) {
        if (!player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) {
            return;
        }
        if (!player.isFallFlying() && !player.tryToStartFallFlying()) {
            return;
        }
        player.setXRot(headroom(player) ? CLIMB : SKIM);
        if (thrust-- <= 0 && player.isInLava() && Hands.hold(player, Items.FIREWORK_ROCKET) == null) {
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            thrust = THRUST;
        }
    }

    private static boolean headroom(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        for (int up = 2; up <= HEADROOM; up++) {
            if (!empty(player.level(), origin.above(up))) {
                return false;
            }
        }
        return true;
    }

    private static void face(AiPlayer player, Vec3 goal) {
        float yaw = (float) Math.toDegrees(Math.atan2(player.getX() - goal.x, goal.z - player.getZ()));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
    }

    private static BlockPos nearest(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos found = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-REACH, -2, -REACH), origin.offset(REACH, 6, REACH))) {
            double distance = pos.distSqr(origin);
            if (distance < best && shore(player.level(), pos)) {
                best = distance;
                found = pos.immutable();
            }
        }
        return found;
    }

    private static boolean shore(Level level, BlockPos pos) {
        return level.hasChunkAt(pos) && !empty(level, pos.below()) && open(level, pos) && open(level, pos.above());
    }

    private static boolean open(Level level, BlockPos pos) {
        return empty(level, pos) && !level.getFluidState(pos).is(FluidTags.LAVA);
    }

    private static boolean empty(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }
}
