package com.fhfelipefh.testmcp.client.companion;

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

    private final String type;
    private final int wanted;
    private LivingEntity target;
    private Walker walker;
    private int killed;
    private int ticks;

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

    private boolean wanted(LivingEntity entity) {
        return type.equals(TriggerParser.HOSTILE) ? entity instanceof Enemy
                : BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals(type);
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (target != null && !target.isAlive()) {
            killed++;
            target = null;
        }
        if (killed >= wanted) {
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
        if (player.distanceTo(target) > MELEE) {
            if (walker == null || ticks++ % REPATH_TICKS == 0) {
                Cell aim = new Cell(target.getBlockX(), target.getBlockY(), target.getBlockZ());
                walker = new Walker(cell -> cell.distance(aim) <= MELEE - 1, aim);
            }
            return walker.tick(player) == Walker.State.FAILED ? ToolResult.fail("No path to " + type) : null;
        }
        Walker.halt(player);
        walker = null;
        if (!Items.hold(player, stack -> stack.typeHolder().is(ItemTags.SWORDS))) {
            Items.hold(player, stack -> stack.typeHolder().is(ItemTags.AXES));
        }
        Actions.face(player, target.getEyePosition());
        if (player.getAttackStrengthScale(0.5F) >= 1.0F) {
            player.attack(target);
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        }
        return null;
    }
}
