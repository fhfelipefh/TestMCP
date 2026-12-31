package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.Animal;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BreedTask implements Task {

    private static final double RADIUS = 16;
    private static final double REACH = 3.0;
    private static final int REPATH_TICKS = 10;
    private static final int GIVE_UP = 200;

    private final String type;
    private final int wanted;
    private final Set<Integer> skipped = new HashSet<>();
    private Animal target;
    private Animal partner;
    private Walker walker;
    private int fed;
    private int ticks;

    public BreedTask(String type, int pairs) {
        this.type = type.contains(":") ? type : "minecraft:" + type;
        this.wanted = pairs * 2;
    }

    @Override
    public String describe() {
        return "breeding " + type + ", fed " + fed + " of " + wanted;
    }

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (fed >= wanted) {
            return ToolResult.ok("Fed " + fed + " animals");
        }
        if (target == null) {
            target = next(player);
            walker = null;
            ticks = 0;
            if (target == null) {
                return fed > 0 ? ToolResult.ok("Fed " + fed + " animals, no more ready")
                        : ToolResult.fail("No adult " + type + " ready nearby, or no food for it");
            }
        }
        if (!target.isAlive() || ticks++ > GIVE_UP) {
            skipped.add(target.getId());
            target = null;
            return null;
        }
        if (player.distanceTo(target) > REACH) {
            Cell aim = new Cell(target.getBlockX(), target.getBlockY(), target.getBlockZ());
            if (walker == null || ticks % REPATH_TICKS == 0) {
                walker = new Walker(cell -> cell.distance(aim) <= 1.5, aim);
            }
            if (walker.tick(player) == Walker.State.FAILED) {
                skipped.add(target.getId());
                target = null;
            }
            return null;
        }
        Walker.halt(player);
        Actions.face(player, target.getEyePosition());
        Animal animal = target;
        if (Items.hold(player, stack -> !stack.isEmpty() && animal.isFood(stack))) {
            player.interactOn(animal, InteractionHand.MAIN_HAND, animal.position());
            if (animal.isInLove()) {
                fed++;
                partner = fed % 2 == 1 ? animal : null;
            }
        }
        skipped.add(animal.getId());
        target = null;
        return null;
    }

    private Animal next(AiPlayer player) {
        List<Animal> animals = player.level().getEntitiesOfClass(Animal.class,
                player.getBoundingBox().inflate(RADIUS), animal -> animal.isAlive() && !animal.isBaby()
                        && animal.canFallInLove() && !skipped.contains(animal.getId())
                        && BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType()).toString().equals(type));
        return animals.stream().filter(animal -> Items.hold(player,
                        stack -> !stack.isEmpty() && animal.isFood(stack)))
                .min(Comparator.comparingDouble(animal -> partner == null ? player.distanceTo(animal)
                        : partner.distanceTo(animal))).orElse(null);
    }
}
