package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.Item;

import java.util.Comparator;
import java.util.List;

public class RaidTask implements Task {

    static final String BOTTLE = "minecraft:ominous_bottle";

    private static final String EVOKER = "minecraft:evoker";
    private static final String TOTEM = "minecraft:totem_of_undying";
    private static final double RANGE = 96;
    private static final double ENGAGE = 24;
    private static final float HURT = 14;
    private static final float GIVE_UP = 7;
    private static final int OVER_TICKS = 2400;
    private static final int RAID_TICKS = 24000;
    private static final int VILLAGE_RADIUS = 768;

    private final PlaceStore places;
    private Task task;
    private Walker walker;
    private Pickup pickup;
    private boolean searched;
    private boolean raided;
    private int quiet;
    private int ticks;

    public RaidTask(PlaceStore places) {
        this.places = places;
    }

    @Override
    public String describe() {
        return raided ? "fighting a raid for a totem" : "starting a raid for a totem";
    }

    @Override
    public void resume() {
        walker = null;
        pickup = null;
        if (task != null) {
            task.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        Item totem = Items.item(TOTEM);
        if (Items.count(player, totem) > 0) {
            return ToolResult.ok("Got a totem of undying from the raid");
        }
        if (player.level().getDifficulty().getId() < Difficulty.NORMAL.getId()) {
            return ToolResult.fail("Raids only bring evokers on normal or hard difficulty");
        }
        if (ticks++ > RAID_TICKS) {
            return ToolResult.fail("The raid took too long");
        }
        if (!player.gameMode.isCreative() && player.getHealth() < GIVE_UP) {
            return ToolResult.fail("The raid is too dangerous for me");
        }
        if (eat(player) || loot(player, totem)) {
            return null;
        }
        if (task != null) {
            ToolResult result = task.tick(player);
            if (result == null) {
                return null;
            }
            boolean searching = task instanceof SearchTask;
            task = null;
            return searching && result.error() ? result : null;
        }
        List<Raider> raiders = player.level().getEntitiesOfClass(Raider.class,
                player.getBoundingBox().inflate(RANGE), Raider::isAlive);
        if (!raiders.isEmpty()) {
            raided = true;
            quiet = 0;
            fight(player, raiders);
            return null;
        }
        return raided ? waitOut(player) : provoke(player);
    }

    private ToolResult waitOut(AiPlayer player) {
        Walker.halt(player);
        return quiet++ > OVER_TICKS ? ToolResult.fail("The raid ended without giving me a totem") : null;
    }

    private void fight(AiPlayer player, List<Raider> raiders) {
        LivingEntity target = raiders.stream()
                .min(Comparator.comparingDouble(player::distanceToSqr)).orElseThrow();
        if (player.distanceTo(target) > ENGAGE) {
            if (walker == null || ticks % 40 == 0) {
                Cell aim = new Cell(target.getBlockX(), target.getBlockY(), target.getBlockZ());
                walker = new Walker(cell -> cell.distance(aim) <= ENGAGE / 2, aim);
            }
            if (walker.tick(player) != Walker.State.MOVING) {
                walker = null;
                Walker.halt(player);
            }
            return;
        }
        walker = null;
        String type = Items.id(target);
        task = type.equals(EVOKER) ? new HarvestTask(EVOKER, TOTEM, 1) : new HuntTask(type, 1);
    }

    private ToolResult provoke(AiPlayer player) {
        if (player.isUsingItem() || player.hasEffect(MobEffects.RAID_OMEN)) {
            raided |= player.hasEffect(MobEffects.RAID_OMEN);
            Walker.halt(player);
            return null;
        }
        if (!player.level().isVillage(player.blockPosition())) {
            if (searched) {
                return ToolResult.fail("I found a village bell but no villagers' village around it");
            }
            searched = true;
            task = SearchTask.any("village", List.of("minecraft:bell"), VILLAGE_RADIUS, places);
            return null;
        }
        if (player.hasEffect(MobEffects.BAD_OMEN)) {
            return null;
        }
        Item bottle = Items.item(BOTTLE);
        if (!Items.hold(player, stack -> stack.getItem() == bottle)) {
            return ToolResult.fail("Give me an ominous bottle to start a raid");
        }
        Walker.halt(player);
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        return null;
    }

    private boolean loot(AiPlayer player, Item totem) {
        if (pickup == null) {
            pickup = player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(ENGAGE * 2),
                            item -> item.getItem().getItem() == totem).stream().findFirst()
                    .map(item -> new Pickup(item.position(), 4)).orElse(null);
        }
        if (pickup != null && pickup.tick(player)) {
            pickup = null;
        }
        return pickup != null;
    }

    private static boolean eat(AiPlayer player) {
        Item apple = Items.item("minecraft:golden_apple");
        if (player.isUsingItem()) {
            return player.getUseItem().getItem() == apple;
        }
        if (player.gameMode.isCreative() || player.getHealth() >= HURT || player.getAbsorptionAmount() > 0
                || !Items.hold(player, stack -> stack.getItem() == apple)) {
            return false;
        }
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        return true;
    }
}
