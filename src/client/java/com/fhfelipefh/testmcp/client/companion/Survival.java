package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.level.block.Blocks;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

final class Survival {

    private static final int WATER = 12;
    private static final int SURFACE = 8;
    private static final int LOW_AIR = 100;
    private static final int SICK = 14;
    private static final int SCOOP_TRIES = 20;

    private BlockPos poured;
    private BlockPos pool;
    private BlockPos gasp;
    private Walker walker;
    private Task digging;
    private int scoops;
    private boolean busy;

    boolean active(AiPlayer player, Instincts instincts) {
        boolean urgent = !player.gameMode.isCreative() && (instincts.on("air") && drowning(player)
                || instincts.on("stuck") && (player.isInWall() || frozen(player))
                || instincts.on("fire") && burning(player) && fireAnswer(player)
                || instincts.on("poison") && sick(player));
        busy = urgent || poured != null || digging != null;
        if (!busy) {
            pool = null;
            gasp = null;
            walker = null;
        }
        return busy;
    }

    void apply(AiPlayer player) {
        player.setShiftKeyDown(false);
        player.setSprinting(false);
        if (digging != null || player.isInWall() || frozen(player)) {
            player.setJumping(frozen(player));
            dig(player);
        } else if (drowning(player)) {
            surface(player);
        } else if (burning(player)) {
            extinguish(player);
        } else if (poured != null) {
            scoop(player);
        } else {
            drinkMilk(player);
        }
    }

    private static boolean frozen(AiPlayer player) {
        return snow(player, player.blockPosition()) || snow(player, BlockPos.containing(player.getEyePosition()));
    }

    private static boolean snow(AiPlayer player, BlockPos pos) {
        return player.level().getBlockState(pos).is(Blocks.POWDER_SNOW);
    }

    private static boolean burning(AiPlayer player) {
        return player.isOnFire() && !player.isInLava() && !player.hasEffect(MobEffects.FIRE_RESISTANCE);
    }

    private static boolean drowning(AiPlayer player) {
        return player.isEyeInFluid(FluidTags.WATER) && player.getAirSupply() < LOW_AIR;
    }

    private static boolean sick(AiPlayer player) {
        return (player.hasEffect(MobEffects.POISON) || player.hasEffect(MobEffects.WITHER))
                && player.getHealth() < SICK && Items.count(player, Items.item("milk_bucket")) > 0;
    }

    private boolean fireAnswer(AiPlayer player) {
        return bucket(player) || FireWard.carried(player) || water(player) != null;
    }

    private static boolean bucket(AiPlayer player) {
        return player.level().dimension() != Level.NETHER && Items.count(player, Items.item("water_bucket")) > 0;
    }

    private void extinguish(AiPlayer player) {
        if (bucket(player) && player.onGround() && poured == null) {
            BlockPos feet = player.blockPosition();
            Items.hold(player, stack -> stack.getItem() == Items.item("water_bucket"));
            Actions.face(player, Vec3.atBottomCenterOf(feet));
            Walker.halt(player);
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            if (player.level().getFluidState(feet).is(FluidTags.WATER)) {
                poured = feet;
                scoops = 0;
                return;
            }
        }
        BlockPos found = water(player);
        if (found != null) {
            walk(player, found);
            return;
        }
        FireWard.drinking(player);
    }

    private void scoop(AiPlayer player) {
        boolean taken = !player.level().getFluidState(poured).isSource();
        if (taken || scoops++ > SCOOP_TRIES) {
            poured = null;
            return;
        }
        Walker.halt(player);
        Items.hold(player, stack -> stack.getItem() == Items.item("bucket"));
        Actions.face(player, Vec3.atCenterOf(poured));
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    private void walk(AiPlayer player, BlockPos goal) {
        if (!goal.equals(pool)) {
            pool = goal;
            Cell aim = new Cell(goal.getX(), goal.getY(), goal.getZ());
            walker = new Walker(cell -> cell.distance(aim) < 1, aim);
        }
        if (walker == null || walker.tick(player) != Walker.State.MOVING) {
            walker = null;
            head(player, Vec3.atBottomCenterOf(goal));
        }
    }

    private void surface(AiPlayer player) {
        if (gasp == null || !breathable(player.level(), gasp)) {
            gasp = nearest(player, SURFACE, SURFACE, pos -> breathable(player.level(), pos));
        }
        player.setJumping(true);
        if (gasp != null) {
            head(player, Vec3.atBottomCenterOf(gasp));
        }
    }

    private void dig(AiPlayer player) {
        if (digging == null) {
            BlockPos eyes = BlockPos.containing(player.getEyePosition());
            digging = new BreakTask(frozen(player) && !snow(player, eyes) ? player.blockPosition() : eyes);
        }
        if (digging.tick(player) != null) {
            digging = null;
        }
    }

    private static void drinkMilk(AiPlayer player) {
        if (!player.isUsingItem() && Items.hold(player, stack -> stack.getItem() == Items.item("milk_bucket"))) {
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        }
    }

    private static void head(AiPlayer player, Vec3 goal) {
        float yaw = (float) Math.toDegrees(Math.atan2(player.getX() - goal.x, goal.z - player.getZ()));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.zza = Math.hypot(goal.x - player.getX(), goal.z - player.getZ()) > 0.2 ? 1.0F : 0.0F;
        player.setJumping(player.horizontalCollision || player.isEyeInFluid(FluidTags.WATER));
    }

    private static BlockPos water(AiPlayer player) {
        return nearest(player, WATER, 3,
                pos -> player.level().getFluidState(pos).is(FluidTags.WATER));
    }

    private static boolean breathable(Level level, BlockPos pos) {
        return level.getFluidState(pos.below()).is(FluidTags.WATER) && level.getBlockState(pos).isAir();
    }

    private static BlockPos nearest(AiPlayer player, int reach, int height,
                                    Predicate<BlockPos> wanted) {
        BlockPos origin = player.blockPosition();
        BlockPos found = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-reach, -height, -reach),
                origin.offset(reach, height, reach))) {
            double distance = pos.distSqr(origin);
            if (distance < best && player.level().hasChunkAt(pos) && wanted.test(pos)) {
                best = distance;
                found = pos.immutable();
            }
        }
        return found;
    }
}
