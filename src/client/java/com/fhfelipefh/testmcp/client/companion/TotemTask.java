package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;

import java.util.Comparator;

public class TotemTask implements Task {

    private static final String TOTEM = "minecraft:totem_of_undying";
    private static final String EVOKER = "minecraft:evoker";
    private static final int STEP = 64;
    private static final double FAR = 48;
    private static final double AT_MANSION = 24;
    private static final int LOOK = 64;
    private static final int SEARCH = 96;
    private static final int LOST_LEGS = 6;
    private static final int LEG_TICKS = 1200;
    private static final int BREACHES = 4;
    private static final float GIVE_UP_HEALTH = 12;
    private static final double SAFE_AGAIN = 12;
    private static final int RETRIES = 3;
    private static final float RESTED = 18;
    private static final int REST_TICKS = 600;

    private final PlaceStore places;
    private Cell mansion;
    private Cell origin;
    private boolean fleeing;
    private Task task;
    private Walker walker;
    private Walker bringing;
    private boolean travelled;
    private boolean returning;
    private int ticks;
    private int lost;
    private int breaches;
    private int retries;
    private int resting;

    public TotemTask(PlaceStore places) {
        this.places = places;
    }

    @Override
    public String describe() {
        return task != null ? "getting a totem, " + task.describe()
                : mansion != null ? "going to the mansion at " + mansion.x() + " " + mansion.z() : "getting a totem";
    }

    @Override
    public void resume() {
        walker = null;
        bringing = null;
        if (task != null) {
            task.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        Item totem = Items.item(TOTEM);
        if (!returning && Items.count(player, totem) > 0) {
            returning = true;
            task = null;
            walker = null;
        }
        origin = origin == null ? Walker.cell(player) : origin;
        if (!returning && !fleeing && !Instincts.perched(player) && !player.gameMode.isCreative() && player.getHealth() < GIVE_UP_HEALTH) {
            fleeing = true;
            task = null;
            walker = null;
            resting = 0;
        }
        if (fleeing) {
            return flee(player);
        }
        if (resting > 0) {
            rest(player);
            return null;
        }
        if (task != null) {
            ToolResult result = task.tick(player);
            if (result == null) {
                return null;
            }
            boolean hunted = task instanceof HarvestTask;
            boolean breached = task instanceof MineTask;
            task = null;
            walker = null;
            if (hunted && result.error() && result.text().startsWith("Too hurt") && retries++ < RETRIES) {
                resting = REST_TICKS;
                return null;
            }
            if (hunted && result.error() && breaches++ < BREACHES && (task = breach(player)) != null) {
                return null;
            }
            if (!breached && (result.error() || hunted && Items.count(player, totem) == 0)) {
                return ToolResult.fail(result.text() + (returning ? ", I still have the totem" : ", no totem yet"));
            }
            return null;
        }
        if (returning) {
            return deliver(player, totem);
        }
        if (!player.level().getEntities(player, player.getBoundingBox().inflate(LOOK),
                entity -> Items.id(entity).equals(EVOKER) && entity.isAlive()).isEmpty()) {
            boolean close = !player.level().getEntities(player, player.getBoundingBox().inflate(HarvestTask.RANGE),
                    entity -> Items.id(entity).equals(EVOKER) && entity.isAlive()).isEmpty();
            task = close ? new HarvestTask(EVOKER, TOTEM, 1) : new SearchTask(EVOKER, SEARCH, places);
            return null;
        }
        if (mansion == null) {
            mansion = mapped(player);
            if (mansion == null) {
                return ToolResult.fail("No evoker in sight and no woodland explorer map. Give me the map a "
                        + "cartographer villager sells, or lead me to a mansion or a raid");
            }
        }
        double left = Math.hypot(mansion.x() - player.getX(), mansion.z() - player.getZ());
        if (left > AT_MANSION && !travelled) {
            return travel(player, mansion, left);
        }
        if (travelled && ticks++ > LEG_TICKS) {
            return ToolResult.fail("Reached the mansion at " + mansion.x() + " " + mansion.z()
                    + " but found no evoker. It may be inside a room I could not reach");
        }
        if (!travelled) {
            travelled = true;
            ticks = 0;
            task = new SearchTask(EVOKER, SEARCH, places);
        }
        return null;
    }

    private ToolResult travel(AiPlayer player, Cell goal, double left) {
        if (player.isPassenger() || player.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER)
                && Items.count(player, Items.item("firework_rocket")) > 0) {
            task = player.isPassenger() ? new DriveTask(goal.x() + 0.5, goal.z() + 0.5)
                    : new FlyTask(goal.x() + 0.5, goal.z() + 0.5, player.level().getMinY());
            return null;
        }
        if (walker == null) {
            double share = Math.min(1, STEP / left);
            int x = (int) Math.round(player.getX() + (goal.x() - player.getX()) * share);
            int z = (int) Math.round(player.getZ() + (goal.z() - player.getZ()) * share);
            walker = new Walker(cell -> Math.hypot(cell.x() - x, cell.z() - z) <= 8,
                    new Cell(x, player.getBlockY(), z));
            ticks = 0;
        }
        Walker.State state = walker.tick(player);
        if (state == Walker.State.MOVING && ticks++ < LEG_TICKS) {
            return null;
        }
        walker = null;
        lost = state == Walker.State.ARRIVED ? 0 : lost + 1;
        return lost < LOST_LEGS ? null
                : ToolResult.fail("Cannot find a way to " + goal.x() + " " + goal.z());
    }

    private ToolResult flee(AiPlayer player) {
        double left = Math.hypot(origin.x() - player.getX(), origin.z() - player.getZ());
        ToolResult lost = left > SAFE_AGAIN ? travel(player, origin, left) : null;
        if (task != null && task.tick(player) != null) {
            task = null;
        }
        if (left > SAFE_AGAIN && lost == null) {
            return null;
        }
        Walker.halt(player);
        return ToolResult.fail("Too dangerous, I backed off to " + Walker.cell(player) + " without the totem");
    }

    private void rest(AiPlayer player) {
        resting = player.getHealth() >= RESTED ? 0 : resting - 1;
        Item apple = Items.item("minecraft:golden_apple");
        if (resting > 0 && !player.isUsingItem() && Items.hold(player, stack -> stack.getItem() == apple)) {
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        }
    }

    private static Task breach(AiPlayer player) {
        return player.level().getEntities(player, player.getBoundingBox().inflate(HarvestTask.RANGE),
                        entity -> Items.id(entity).equals(EVOKER) && entity.isAlive()).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr))
                .map(evoker -> evoker.blockPosition().below())
                .map(floor -> new MineTask(player.level().getBlockState(floor).getBlock(), 1, floor))
                .orElse(null);
    }

    private static Cell mapped(AiPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            var decorations = stack.get(DataComponents.MAP_DECORATIONS);
            if (decorations == null) {
                continue;
            }
            for (var entry : decorations.decorations().values()) {
                if (entry.type().value() == MapDecorationTypes.WOODLAND_MANSION.value()) {
                    return new Cell((int) entry.x(), player.getBlockY(), (int) entry.z());
                }
            }
        }
        return null;
    }

    private ToolResult deliver(AiPlayer player, Item totem) {
        ServerPlayer owner = Companion.owner(player.level().getServer());
        if (owner == null || owner.level() != player.level()) {
            return ToolResult.fail("I have a totem of undying, but you are in another dimension");
        }
        double left = Math.hypot(owner.getX() - player.getX(), owner.getZ() - player.getZ());
        if (left > FAR) {
            ToolResult stuck = travel(player, new Cell(owner.getBlockX(), owner.getBlockY(), owner.getBlockZ()), left);
            return stuck == null ? null : ToolResult.fail(stuck.text() + ". I have the totem at "
                    + Walker.cell(player).x() + " " + Walker.cell(player).y() + " " + Walker.cell(player).z()
                    + ", come and ask me again");
        }
        if (player.distanceTo(owner) > 3) {
            if (bringing == null || ticks++ % 20 == 0) {
                Cell aim = new Cell(owner.getBlockX(), owner.getBlockY(), owner.getBlockZ());
                bringing = new Walker(cell -> cell.distance(aim) <= 2, aim);
            }
            return bringing.tick(player) == Walker.State.FAILED
                    ? ToolResult.fail("I have a totem of undying but cannot reach you") : null;
        }
        Walker.halt(player);
        if (player.getOffhandItem().getItem() == totem) {
            Inventory inventory = player.getInventory();
            ItemStack held = player.getMainHandItem();
            inventory.setItem(inventory.getSelectedSlot(), player.getOffhandItem().copy());
            player.setItemSlot(EquipmentSlot.OFFHAND, held.copy());
        }
        ToolResult given = Interactions.give(player, owner, totem, 1);
        return given.error() ? given : ToolResult.ok("Delivered a totem of undying");
    }
}
