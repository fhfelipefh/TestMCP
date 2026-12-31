package com.fhfelipefh.testmcp.client.companion;

import java.util.HashMap;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.Phrases;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;

public class HerdTask implements Task {

    private enum Stage {
        FETCH, BRING, ENTER, LEAVE
    }

    private static final String LEAD = "minecraft:lead";
    private static final double RANGE = 48;
    private static final double REACH = 2.5;
    private static final double LAG = 5.0;
    private static final int PATIENCE = 900;
    private static final int REPATH = 20;

    private final String type;
    private final int wanted;
    private final String name;
    private final PlaceStore places;
    private final Set<Integer> done = new HashSet<>();
    private Paddock pen;
    private Animal animal;
    private Stage stage;
    private Walker walker;
    private int ticks;
    private int brought;
    private int before = -1;
    private Pickup pickup;
    private final Map<Integer, Integer> attempts = new HashMap<>();

    public HerdTask(String type, int wanted, String name, PlaceStore places) {
        this.type = type.contains(":") ? type : "minecraft:" + type;
        this.wanted = wanted;
        this.name = name;
        this.places = places;
    }

    @Override
    public String describe() {
        return "herding " + type + " " + brought + "/" + wanted + (stage == null ? "" : ", " + stage);
    }

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (pen == null) {
            Map<String, PlaceStore.Place> known = places
                    .forWorld(player.level().getServer().getWorldData().getLevelName());
            PlaceStore.Place from = known.get(Phrases.normalize(name));
            PlaceStore.Place to = known.get(Phrases.normalize(name + " end"));
            if (from == null || to == null) {
                return ToolResult.fail("No pen called " + name + ", build one with ai_pen");
            }
            pen = new Paddock(from.x(), from.y(), from.z(), to.x(), to.z());
        }
        if (before < 0) {
            before = inside(player);
        }
        if (pickup != null) {
            if (pickup.tick(player)) {
                pickup = null;
            }
            return null;
        }
        if (animal == null) {
            brought = Math.max(brought, inside(player) - before);
            if (brought >= wanted) {
                return ToolResult.ok("Brought " + brought + " " + type + ", " + inside(player) + " inside " + name);
            }
            animal = next(player);
            if (animal == null) {
                return brought > 0 || inside(player) > 0
                        ? ToolResult.ok("Brought " + brought + " " + type + ", " + inside(player) + " inside " + name
                        + ", no more outside nearby")
                        : ToolResult.fail("No " + type + " nearby, or no lead or food to attract it");
            }
            move(Stage.FETCH);
        }
        if (!animal.isAlive() || ticks++ > PATIENCE) {
            give(player);
            return null;
        }
        switch (stage) {
            case FETCH -> fetch(player);
            case BRING -> bring(player);
            case ENTER -> enter(player);
            case LEAVE -> leave(player);
        }
        return null;
    }

    private void move(Stage next) {
        stage = next;
        walker = null;
        ticks = 0;
    }

    private void give(AiPlayer player) {
        unleash(player);
        Gates.set(player, pen, false);
        Walker.halt(player);
        retry();
    }

    private void retry() {
        if (attempts.merge(animal.getId(), 1, Integer::sum) > 1) {
            done.add(animal.getId());
        }
        animal = null;
    }

    private void fetch(AiPlayer player) {
        if (player.distanceTo(animal) > REACH) {
            if (walker == null || ticks % REPATH == 0) {
                walker = Gates.to(animal.blockPosition(), 1.5);
            }
            walker.tick(player);
            return;
        }
        Walker.halt(player);
        if (Items.hold(player, stack -> Items.id(stack.getItem()).equals(LEAD))) {
            Actions.face(player, animal.getEyePosition());
            player.interactOn(animal, InteractionHand.MAIN_HAND, animal.position());
        }
        if (!animal.isLeashed() && !offer(player)) {
            give(player);
            return;
        }
        move(Stage.BRING);
    }

    private boolean offer(AiPlayer player) {
        return Items.hold(player, stack -> !stack.isEmpty() && animal.isFood(stack));
    }

    private boolean waiting(AiPlayer player) {
        if (!animal.isLeashed()) {
            offer(player);
        }
        if (player.distanceTo(animal) <= LAG) {
            return false;
        }
        Walker.halt(player);
        walker = null;
        Actions.face(player, animal.getEyePosition());
        return true;
    }

    private void bring(AiPlayer player) {
        if (waiting(player)) {
            return;
        }
        if (walker == null) {
            walker = Gates.to(pen.outside(), 0.8);
        }
        Walker.State state = walker.tick(player);
        if (state == Walker.State.ARRIVED) {
            Gates.set(player, pen, true);
            if (!animal.isLeashed()) {
                offer(player);
            }
            move(Stage.ENTER);
        } else if (state == Walker.State.FAILED) {
            walker = null;
        }
    }

    private void enter(AiPlayer player) {
        if (!animal.isLeashed()) {
            offer(player);
        }
        if (walker == null) {
            walker = Gates.to(pen.back(), 0.8);
        }
        if (walker.tick(player) != Walker.State.MOVING) {
            walker = null;
            if (pen.holds(animal)) {
                unleash(player);
                Items.hold(player, ItemStack::isEmpty);
                move(Stage.LEAVE);
            }
        }
    }

    private void leave(AiPlayer player) {
        if (walker == null) {
            walker = Gates.to(pen.outside(), 0.8);
        }
        if (walker.tick(player) == Walker.State.MOVING) {
            return;
        }
        Gates.set(player, pen, false);
        if (pen.holds(animal)) {
            animal = null;
        } else {
            retry();
        }
    }

    private void unleash(AiPlayer player) {
        if (animal.isAlive() && animal.isLeashed() && player.distanceTo(animal) <= LAG) {
            Items.hold(player, ItemStack::isEmpty);
            player.interactOn(animal, InteractionHand.MAIN_HAND, animal.position());
            pickup = new Pickup(animal.position(), REACH + LAG);
        }
    }

    private int inside(AiPlayer player) {
        return player.level().getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(RANGE),
                found -> found.isAlive() && pen.holds(found) && Items.id(found).equals(type)).size();
    }

    private Animal next(AiPlayer player) {
        boolean lead = Items.count(player, Items.item(LEAD)) > 0;
        return player.level().getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(RANGE),
                        found -> found.isAlive() && !done.contains(found.getId()) && !pen.holds(found)
                                && Items.id(found).equals(type)
                                && (lead || Items.hold(player, stack -> !stack.isEmpty() && found.isFood(stack))))
                .stream().min(Comparator.comparingDouble(player::distanceTo)).orElse(null);
    }
}
