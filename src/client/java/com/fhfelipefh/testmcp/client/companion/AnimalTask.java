package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.component.SwingAnimation;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AnimalTask implements Task {

    private static final double RADIUS = 24;
    private static final double REACH = 3.0;
    private static final int REPATH_TICKS = 10;
    private static final int GIVE_UP = 400;
    private static final int BETWEEN = 12;
    private static final int PICKUP_TICKS = 60;
    private static final double LURE = 9;
    private static final int LURE_TICKS = 1200;
    private static final int HORSE_TICKS = 2400;

    public enum Job {
        SHEAR("shears", List.of("minecraft:sheep"), List.of("minecraft:shears")),
        MILK("milked", List.of("minecraft:cow", "minecraft:mooshroom", "minecraft:goat"), List.of("minecraft:bucket")),
        WOLF("tamed", List.of("minecraft:wolf"), List.of("minecraft:bone")),
        CAT("tamed", List.of("minecraft:cat"), List.of("minecraft:cod", "minecraft:salmon")),
        PARROT("tamed", List.of("minecraft:parrot"), List.of("minecraft:wheat_seeds", "minecraft:melon_seeds",
                "minecraft:pumpkin_seeds", "minecraft:beetroot_seeds")),
        HORSE("tamed", List.of("minecraft:horse", "minecraft:donkey", "minecraft:mule"), List.of("minecraft:saddle"));

        private final String done;
        private final List<String> animals;
        private final List<String> items;

        Job(String done, List<String> animals, List<String> items) {
            this.done = done;
            this.animals = animals;
            this.items = items;
        }

        private boolean tames() {
            return this == WOLF || this == CAT || this == PARROT;
        }
    }

    private final Job job;
    private final int wanted;
    private final Set<Integer> skipped = new HashSet<>();
    private Animal target;
    private Walker walker;
    private Cell drops;
    private int finished;
    private int ticks;

    public AnimalTask(Job job, int count) {
        this.job = job;
        this.wanted = count;
    }

    @Override
    public String describe() {
        return "working with animals, " + finished + " of " + wanted + " " + job.done;
    }

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (drops != null) {
            return collect(player);
        }
        if (job == Job.HORSE && target != null && player.getVehicle() == target) {
            return ride(player);
        }
        if (finished >= wanted) {
            return ToolResult.ok(finished + " " + job.done);
        }
        if (target == null) {
            target = next(player);
            walker = null;
            ticks = 0;
            if (target == null) {
                return finished > 0 ? ToolResult.ok(finished + " " + job.done + ", no more ready nearby")
                        : ToolResult.fail("No " + String.join(" or ", job.animals) + " ready nearby");
            }
        }
        if (!target.isAlive() || ticks++ > (job == Job.CAT ? LURE_TICKS : job == Job.HORSE ? HORSE_TICKS : GIVE_UP)) {
            forget();
            return null;
        }
        if (job == Job.CAT && player.distanceTo(target) > REACH && player.distanceTo(target) <= LURE) {
            Walker.halt(player);
            walker = null;
            Items.hold(player, stack -> job.items.contains(Items.id(stack.getItem())));
            Actions.face(player, target.getEyePosition());
            return null;
        }
        if (player.distanceTo(target) > REACH) {
            Cell aim = new Cell(target.getBlockX(), target.getBlockY(), target.getBlockZ());
            if (walker == null || ticks % REPATH_TICKS == 0) {
                walker = new Walker(cell -> cell.distance(aim) <= 1.5, aim);
            }
            if (walker.tick(player) == Walker.State.FAILED) {
                forget();
            }
            return null;
        }
        Walker.halt(player);
        walker = null;
        Actions.face(player, target.getEyePosition());
        if (ticks % BETWEEN != 0) {
            return null;
        }
        if (job == Job.HORSE) {
            return horse(player);
        }
        if (!Items.hold(player, stack -> job.items.contains(Items.id(stack.getItem())))) {
            return ToolResult.fail("You need " + String.join(" or ", job.items) + ", " + finished + " " + job.done);
        }
        player.interactOn(target, InteractionHand.MAIN_HAND, target.getBoundingBox().getCenter().subtract(target.position()));
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        if (job.tames() && !((TamableAnimal) target).isTame()) {
            return null;
        }
        finished++;
        if (job == Job.SHEAR) {
            drops = new Cell(target.getBlockX(), target.getBlockY(), target.getBlockZ());
            ticks = 0;
        }
        if (job == Job.MILK) {
            target = null;
        } else {
            forget();
        }
        return null;
    }

    private ToolResult ride(AiPlayer player) {
        if (ticks++ > HORSE_TICKS) {
            player.stopRiding();
            forget();
        } else if (((AbstractHorse) target).isTamed()) {
            player.stopRiding();
        }
        return null;
    }

    private ToolResult horse(AiPlayer player) {
        AbstractHorse horse = (AbstractHorse) target;
        if (!horse.isTamed()) {
            if (!Items.hold(player, ItemStack::isEmpty)) {
                return ToolResult.fail("Free one hotbar slot so I can mount with an empty hand");
            }
            interact(player);
            return null;
        }
        boolean saddled = !horse.getItemBySlot(EquipmentSlot.SADDLE).isEmpty();
        if (!saddled && Items.hold(player, stack -> job.items.contains(Items.id(stack.getItem())))) {
            interact(player);
            saddled = !horse.getItemBySlot(EquipmentSlot.SADDLE).isEmpty();
        }
        finished++;
        forget();
        return ToolResult.ok("Tamed " + (saddled ? "and saddled, ride it with ai_use on it and ai_drive"
                : "but no saddle to put on, craft or find one"));
    }

    private void interact(AiPlayer player) {
        player.interactOn(target, InteractionHand.MAIN_HAND,
                target.getBoundingBox().getCenter().subtract(target.position()));
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
    }

    private ToolResult collect(AiPlayer player) {
        if (walker == null) {
            Cell spot = drops;
            walker = new Walker(cell -> cell.distance(spot) <= 0.5, spot);
        }
        Walker.State state = walker.tick(player);
        if (ticks++ > PICKUP_TICKS || state != Walker.State.MOVING && ticks > BETWEEN) {
            Walker.halt(player);
            walker = null;
            drops = null;
        }
        return null;
    }

    private void forget() {
        skipped.add(target.getId());
        target = null;
    }

    private Animal next(AiPlayer player) {
        return player.level().getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(RADIUS), this::ready)
                .stream().min(Comparator.comparingDouble(player::distanceTo)).orElse(null);
    }

    private boolean ready(Animal animal) {
        if (!animal.isAlive() || animal.isBaby() || skipped.contains(animal.getId())
                || !job.animals.contains(Items.id(animal))) {
            return false;
        }
        if (job == Job.SHEAR) {
            return animal instanceof Shearable sheared && sheared.readyForShearing();
        }
        if (job == Job.HORSE) {
            return animal instanceof AbstractHorse horse
                    && (!horse.isTamed() || horse.getItemBySlot(EquipmentSlot.SADDLE).isEmpty());
        }
        return !job.tames() || animal instanceof TamableAnimal pet && !pet.isTame();
    }
}
