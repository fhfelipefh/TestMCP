package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.phys.Vec3;

final class Archery {

    private static final double NEAR = 4.0;
    private static final double FAR = 8.0;
    private static final double RANGE = 24;
    private static final double SPEED = 3.0;
    private static final double GRAVITY = 0.05;
    private static final double BACK = 7.0;
    private static final int DRAW = 22;

    private Archery() {
    }

    static boolean shoot(AiPlayer player, LivingEntity target) {
        double distance = player.distanceTo(target);
        boolean dangerous = target instanceof Blaze || target instanceof Creeper;
        if (Items.id(target).equals("minecraft:enderman") || distance > RANGE || distance < (dangerous ? NEAR : FAR)
                || !player.hasLineOfSight(target) || !ready(player)) {
            if (player.isUsingItem() && player.getUseItem().getItem() instanceof BowItem) {
                player.stopUsingItem();
            }
            return false;
        }
        double ticks = distance / SPEED;
        Vec3 motion = target.getKnownMovement();
        Actions.face(player, target.getBoundingBox().getCenter()
                .add(motion.x * ticks, GRAVITY * ticks * ticks / 2, motion.z * ticks));
        player.zza = target instanceof Creeper && distance < BACK ? -1.0F : 0.0F;
        if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof BowItem)) {
            player.stopUsingItem();
            player.startUsingItem(InteractionHand.MAIN_HAND);
        } else if (player.getTicksUsingItem() >= DRAW) {
            player.releaseUsingItem();
        }
        return true;
    }

    private static boolean ready(AiPlayer player) {
        boolean ammunition = player.gameMode.isCreative()
                || Items.hold(player, stack -> stack.getItem() instanceof ArrowItem);
        return ammunition && Items.hold(player, stack -> stack.getItem() instanceof BowItem);
    }
}
