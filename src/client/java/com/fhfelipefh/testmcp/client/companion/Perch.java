package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.Item;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

final class Perch {

    private static final int HEIGHT = 3;
    private static final int HEADROOM = 5;
    private static final int CROWD = 2;
    private static final double CLOSE = 7;
    private static final double AROUND = 12;
    private static final double REACH = 3.0;
    private static final float HURT = 15;
    private static final int PATIENCE = 900;
    private static final int COOLDOWN = 20;

    private final Deque<BlockPos> pillar = new ArrayDeque<>();
    private double jumpFrom = Double.NaN;
    private boolean leaving;
    private int ticks;
    private int rest;

    boolean tick(AiPlayer player) {
        if (rest > 0) {
            rest--;
        }
        List<LivingEntity> close = melee(player, pillar.isEmpty() ? CLOSE : AROUND);
        if (pillar.isEmpty() && Double.isNaN(jumpFrom)) {
            if (rest > 0 || player.gameMode.isCreative() || close.size() < CROWD || !player.onGround()
                    || blocks(player) < HEIGHT || !headroom(player)) {
                return false;
            }
            ticks = 0;
            leaving = false;
        }
        player.perchedAt = player.tickCount;
        leaving |= close.isEmpty() || ticks++ > PATIENCE;
        if (leaving) {
            player.setShiftKeyDown(false);
            return descend(player);
        }
        if (!pillar.isEmpty()) {
            center(player, pillar.peek());
            if (Double.isNaN(jumpFrom) && player.onGround() && player.getY() < pillar.peek().getY() + 0.5) {
                leaving = true;
                return true;
            }
        }
        if (pillar.size() < HEIGHT) {
            rise(player);
        } else {
            Walker.halt(player);
            player.setShiftKeyDown(true);
            if (!eat(player)) {
                strike(player);
            }
        }
        return true;
    }

    private static void center(AiPlayer player, BlockPos column) {
        player.setPos(column.getX() + 0.5, player.getY(), column.getZ() + 0.5);
        player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
    }

    private boolean descend(AiPlayer player) {
        jumpFrom = Double.NaN;
        player.setJumping(false);
        if (pillar.isEmpty() || player.onGround() && player.getY() < pillar.peekLast().getY() + 0.5) {
            pillar.clear();
            player.zza = 0.0F;
            rest = COOLDOWN;
            return false;
        }
        player.zza = 1.0F;
        return true;
    }

    private void rise(AiPlayer player) {
        player.zza = 0.0F;
        player.xxa = 0.0F;
        if (Double.isNaN(jumpFrom)) {
            if (player.onGround()) {
                jumpFrom = Math.floor(player.getY() + 0.2);
                BlockPos feet = player.blockPosition();
                player.setPos(feet.getX() + 0.5, player.getY(), feet.getZ() + 0.5);
                player.setJumping(true);
            }
            return;
        }
        if (player.getY() <= jumpFrom + 1.05) {
            player.setJumping(player.onGround());
            return;
        }
        player.setJumping(false);
        BlockPos spot = BlockPos.containing(player.getX(), jumpFrom, player.getZ());
        Item material = material(player);
        if (material != null && Items.hold(player, stack -> stack.getItem() == material)) {
            Vec3 top = Vec3.atCenterOf(spot.below()).add(0, 0.5, 0);
            Actions.face(player, top);
            player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(top, Direction.UP, spot.below(), false));
            if (!player.level().getBlockState(spot).canBeReplaced()) {
                pillar.push(spot);
            } else {
                leaving = true;
            }
        } else {
            leaving = true;
        }
        jumpFrom = Double.NaN;
    }

    private static boolean eat(AiPlayer player) {
        Item apple = Items.item("minecraft:golden_apple");
        if (player.isUsingItem() && player.getUseItem().getItem() == apple) {
            return true;
        }
        if (player.getHealth() >= HURT || player.getAbsorptionAmount() > 0
                || !Items.hold(player, stack -> stack.getItem() == apple)) {
            return false;
        }
        player.stopUsingItem();
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        return true;
    }

    private static void strike(AiPlayer player) {
        if (!Items.hold(player, stack -> stack.typeHolder().is(ItemTags.SWORDS))) {
            Items.hold(player, stack -> stack.typeHolder().is(ItemTags.AXES));
        }
        Vec3 eye = player.getEyePosition();
        LivingEntity next = enemies(player, AROUND).stream()
                .filter(entity -> entity.getBoundingBox().distanceToSqr(eye) <= REACH * REACH)
                .min(Comparator.comparingDouble(entity -> entity.getBoundingBox().distanceToSqr(eye))).orElse(null);
        if (next == null) {
            return;
        }
        Actions.face(player, next.getBoundingBox().getCenter());
        if (player.getAttackStrengthScale(0.5F) >= 1.0F) {
            player.attack(next);
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        }
    }

    private static List<LivingEntity> enemies(AiPlayer player, double range) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
                entity -> entity instanceof Enemy && entity.isAlive());
    }

    private static List<LivingEntity> melee(AiPlayer player, double range) {
        return enemies(player, range).stream().filter(player::hasLineOfSight).filter(entity -> !(entity instanceof Creeper
                || entity instanceof AbstractSkeleton || entity instanceof Blaze
                || Items.id(entity).equals("minecraft:evoker"))).toList();
    }

    private static Item material(AiPlayer player) {
        return ShelterTask.MATERIALS.stream().map(Items::item).filter(item -> Items.count(player, item) > 0)
                .findFirst().orElse(null);
    }

    private static int blocks(AiPlayer player) {
        return ShelterTask.MATERIALS.stream().mapToInt(id -> Items.count(player, Items.item(id))).sum();
    }

    private static boolean headroom(AiPlayer player) {
        BlockPos feet = player.blockPosition();
        for (int up = 2; up < HEADROOM; up++) {
            if (!player.level().getBlockState(feet.above(up)).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }
}
