package com.fhfelipefh.testmcp.client.companion;

import java.util.Set;
import java.util.HashSet;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.Comparator;
import java.util.List;

public class HarvestTask implements Task {

    static final double RANGE = 32;
    private static final int HERD = 2;
    private static final int DROPS = 24;
    private static final int SETTLE = 20;
    private static final int PICKUP_TICKS = 100;
    private static final int RETURNS = 4;
    private static final double BACK = 6;

    private final String mob;
    private final String item;
    private final int goal;
    private HuntTask hunt;
    private Walker pickup;
    private int ticks;
    private int settle;
    private Cell lastSeen;
    private int returns;
    private final Set<Integer> tried = new HashSet<>();

    public HarvestTask(String mob, String item, int goal) {
        this.mob = mob;
        this.item = item;
        this.goal = goal;
    }

    static boolean fair(LivingEntity entity) {
        return entity.isAlive() && !entity.isBaby() && !entity.hasCustomName();
    }

    @Override
    public String describe() {
        return "hunting " + mob + " for " + item;
    }

    @Override
    public void resume() {
        pickup = null;
        if (hunt != null) {
            hunt.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (mob.equals("minecraft:creeper")) {
            player.huntingCreeper = player.tickCount;
        }
        if (Items.count(player, Items.item(item)) >= goal) {
            return ToolResult.ok("Got " + item);
        }
        if (hunt != null) {
            ToolResult result = hunt.tick(player);
            if (result == null) {
                return null;
            }
            hunt = null;
            settle = SETTLE;
            return result.error() ? result : null;
        }
        if (pickup != null) {
            if (pickup.tick(player) != Walker.State.MOVING || ticks++ > PICKUP_TICKS) {
                Walker.halt(player);
                pickup = null;
            }
            return null;
        }
        if (settle > 0) {
            settle--;
            return null;
        }
        ItemEntity drop = player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(DROPS),
                        entity -> Items.id(entity.getItem().getItem()).equals(item) && !tried.contains(entity.getId())).stream()
                .min(Comparator.comparingDouble(player::distanceTo)).orElse(null);
        if (drop != null) {
            Cell aim = new Cell(drop.getBlockX(), drop.getBlockY(), drop.getBlockZ());
            pickup = new Walker(cell -> cell.distance(aim) < 0.5, aim);
            tried.add(drop.getId());
            ticks = 0;
            return null;
        }
        List<LivingEntity> prey = player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(RANGE), entity -> fair(entity) && Items.id(entity).equals(mob));
        if (prey.isEmpty() && lastSeen != null && returns++ < RETURNS) {
            Cell back = lastSeen;
            pickup = new Walker(cell -> cell.distance(back) <= BACK, back);
            ticks = -PICKUP_TICKS * RETURNS;
            return null;
        }
        if (prey.isEmpty() || prey.getFirst() instanceof Animal && prey.size() <= HERD) {
            return ToolResult.fail(prey.isEmpty() ? "no more " + mob + " nearby for " + item
                    : "leaving the last " + HERD + " " + mob + " alive to breed");
        }
        LivingEntity next = prey.stream().min(Comparator.comparingDouble(player::distanceTo)).orElseThrow();
        lastSeen = new Cell(next.getBlockX(), next.getBlockY(), next.getBlockZ());
        hunt = new HuntTask(next);
        return null;
    }
}
