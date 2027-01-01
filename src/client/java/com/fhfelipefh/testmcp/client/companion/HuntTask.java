package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.monster.Enemy;
import com.fhfelipefh.testmcp.trigger.TriggerParser;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;

import java.util.Comparator;

public class HuntTask implements Task {

    private static final double RADIUS = 24;
    private static final double MELEE = 3.0;
    private static final int REPATH_TICKS = 10;
    private static final double SAFE = 6.0;
    private static final int BLOCKED = 60;
    private static final float FUSE = 0.5F;
    private static final float HURT = 9.0F;
    private static final double ESCAPE = 20;
    private static final int RETREAT_TICKS = 200;

    private final String type;
    private final int wanted;
    private LivingEntity target;
    private Walker walker;
    private Walker retreat;
    private final Perch perch = new Perch();
    private int killed;
    private int ticks;
    private int blocked;

    public HuntTask(String type, int wanted) {
        this.type = type;
        this.wanted = wanted;
    }

    HuntTask(LivingEntity attacker) {
        this(Items.id(attacker), 1);
        target = attacker;
    }

    @Override
    public String describe() {
        return "hunting " + type + " " + killed + "/" + wanted;
    }

    @Override
    public void resume() {
        walker = null;
    }

    private static Walker away(AiPlayer player, LivingEntity threat) {
        Cell from = new Cell(threat.getBlockX(), threat.getBlockY(), threat.getBlockZ());
        int x = player.getBlockX() + 2 * (player.getBlockX() - threat.getBlockX());
        int z = player.getBlockZ() + 2 * (player.getBlockZ() - threat.getBlockZ());
        return new Walker(cell -> cell.distance(from) >= ESCAPE, new Cell(x, player.getBlockY(), z));
    }

    private boolean wanted(LivingEntity entity) {
        return type.equals(TriggerParser.HOSTILE) ? entity instanceof Enemy
                : BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals(type);
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (retreat != null) {
            if (retreat.tick(player) == Walker.State.MOVING && ticks++ < RETREAT_TICKS) {
                return null;
            }
            Walker.halt(player);
            return ToolResult.fail("Too hurt to keep hunting " + type + ", backed off");
        }
        if (perch.tick(player)) {
            walker = null;
            return null;
        }
        if (target != null && target.isAlive() && !player.gameMode.isCreative() && player.getHealth() <= HURT) {
            player.stopUsingItem();
            retreat = away(player, target);
            ticks = 0;
            return null;
        }
        if (target != null && !target.isAlive()) {
            killed++;
            target = null;
            player.zza = 0.0F;
        }
        if (killed >= wanted) {
            player.stopUsingItem();
            return ToolResult.ok("Killed " + killed);
        }
        if (target == null || target.isRemoved()) {
            target = player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RADIUS),
                            entity -> entity.isAlive() && !(entity instanceof Player) && wanted(entity))
                    .stream().min(Comparator.comparingDouble(player::distanceTo)).orElse(null);
            walker = null;
            if (target == null) {
                return killed > 0 ? ToolResult.ok("Killed " + killed + ", no more nearby")
                        : ToolResult.fail("No " + type + " nearby");
            }
        }
        if (target instanceof Creeper) {
            player.huntingCreeper = player.tickCount;
        }
        if (Archery.shoot(player, target)) {
            Walker.halt(player);
            walker = null;
            return null;
        }
        player.zza = 0.0F;
        if (target instanceof Creeper creeper) {
            if (player.distanceTo(target) < SAFE
                    && (creeper.getSwelling(1.0F) > FUSE || player.getAttackStrengthScale(0.5F) < 1.0F)) {
                Walker.halt(player);
                walker = null;
                Actions.face(player, target.getEyePosition());
                player.zza = -1.0F;
                return null;
            }
        }
        boolean shooter = target instanceof Blaze || target instanceof AbstractSkeleton;
        if (player.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS)
                && (shooter && player.distanceTo(target) > MELEE
                || player.distanceTo(target) <= MELEE && player.getAttackStrengthScale(0.5F) < 1.0F)) {
            Actions.face(player, target.getEyePosition());
            if (!player.isUsingItem()) {
                player.startUsingItem(InteractionHand.OFF_HAND);
            }
        }
        if (player.distanceTo(target) > MELEE) {
            if (walker == null || ticks++ % REPATH_TICKS == 0) {
                Cell aim = new Cell(target.getBlockX(), target.getBlockY(), target.getBlockZ());
                walker = new Walker(cell -> cell.distance(aim) <= MELEE - 1, aim);
            }
            if (walker.tick(player) != Walker.State.FAILED) {
                return null;
            }
            walker = null;
            return ++blocked > BLOCKED ? ToolResult.fail("No path to " + type) : null;
        }
        Walker.halt(player);
        walker = null;
        if (!Items.hold(player, stack -> stack.typeHolder().is(ItemTags.SWORDS))) {
            Items.hold(player, stack -> stack.typeHolder().is(ItemTags.AXES));
        }
        Actions.face(player, target.getEyePosition());
        if (player.getAttackStrengthScale(0.5F) >= 1.0F) {
            player.stopUsingItem();
            player.attack(target);
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        }
        return null;
    }
}
