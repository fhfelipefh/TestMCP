package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import com.fhfelipefh.testmcp.trigger.Trigger;
import com.fhfelipefh.testmcp.trigger.TriggerParser;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

import java.nio.file.Path;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class Instincts {

    private static final int HUNGRY = 15;
    private static final int HURT = 10;
    private static final int DANGER = 6;
    private static final int CREEPER = 9;
    private static final int HUNTING = 40;
    private static final int NEAR = 8;
    private static final int RECENT = 100;
    private static final int MAIN = 36;
    private static final int GUARD = 12;
    private static final int CORNERED = 14;
    private static final int CLOSE = 5;
    private static final int MOB = 4;
    private static final String GOLDEN_APPLE = "minecraft:golden_apple";

    private final Path offSwitch;

    public Instincts(Path offSwitch) {
        this.offSwitch = offSwitch;
    }

    public boolean enabled() {
        return !Files.exists(offSwitch);
    }

    public void enable(boolean enabled) throws IOException {
        if (enabled) {
            Files.deleteIfExists(offSwitch);
        } else if (enabled()) {
            Files.createDirectories(offSwitch.getParent());
            Files.createFile(offSwitch);
        }
    }

    List<Trigger> reflexes(AiPlayer player) {
        List<Trigger> reflexes = new ArrayList<>();
        if (!enabled()) {
            return reflexes;
        }
        if (player.getHealth() < DANGER) {
            reflexes.add(reflex("instinct_flee", new Trigger.Condition(TriggerParser.ENTITY_VISIBLE,
                    TriggerParser.HOSTILE, 10, 0, "self"), "flee", "", 70));
        }
        if (player.tickCount - player.huntingCreeper > HUNTING) {
            reflexes.add(urgent("instinct_creeper", new Trigger.Condition(TriggerParser.ENTITY_VISIBLE,
                    "minecraft:creeper", CREEPER, 0, "self")));
        }
        ServerPlayer owner = Companion.owner(player.level().getServer());
        if (owner != null && owner.level() == player.level()) {
            if (owner.getLastHurtByMob() != null && owner.getLastHurtByMob().isAlive()
                    && owner.tickCount - owner.getLastHurtByMobTimestamp() < RECENT) {
                reflexes.add(reflex("instinct_protect", new Trigger.Condition(TriggerParser.ENTITY_VISIBLE,
                        TriggerParser.HOSTILE, GUARD, 0, "owner"), "attack", "", 67));
            }
            if (owner.getHealth() < HURT && remedy(player)) {
                reflexes.add(reflex("instinct_heal_owner", always(), "heal_owner", "", 68));
            }
        }
        if (player.getHealth() < CORNERED && player.level().getEntities(player,
                player.getBoundingBox().inflate(CLOSE), entity -> entity instanceof Enemy && entity.isAlive())
                .size() >= MOB) {
            reflexes.add(reflex("instinct_outnumbered", always(), "flee", "", 69));
        }
        if (attacker(player) != null) {
            reflexes.add(reflex("instinct_defend", always(), "defend", "", 65));
        }
        if (player.getHealth() < HURT && Items.count(player, Items.item(GOLDEN_APPLE)) > 0) {
            reflexes.add(reflex("instinct_heal", always(), "eat", GOLDEN_APPLE, 60));
        }
        if (player.getFoodData().getFoodLevel() < HUNGRY && hasFood(player)) {
            reflexes.add(reflex("instinct_eat", always(), "eat", "", 40));
        }
        return reflexes;
    }

    static LivingEntity attacker(AiPlayer player) {
        LivingEntity attacker = player.getLastHurtByMob();
        return attacker != null && attacker.isAlive() && !(attacker instanceof Player)
                && attacker.level() == player.level() && player.distanceTo(attacker) <= NEAR
                && player.tickCount - player.getLastHurtByMobTimestamp() < RECENT ? attacker : null;
    }

    void dress(AiPlayer player) {
        if (!enabled()) {
            return;
        }
        Inventory inventory = player.getInventory();
        charm(player, inventory);
        spare(player, inventory);
        guard(player, inventory);
        for (int slot = 0; slot < MAIN; slot++) {
            ItemStack stack = inventory.getItem(slot);
            Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
            if (equippable == null || !equippable.slot().isArmor()) {
                continue;
            }
            ItemStack worn = player.getItemBySlot(equippable.slot());
            if (armor(stack, equippable.slot()) > armor(worn, equippable.slot())) {
                player.setItemSlot(equippable.slot(), stack.copy());
                inventory.setItem(slot, worn.copy());
            }
        }
    }

    private static boolean remedy(AiPlayer player) {
        return player.getInventory().hasAnyMatching(stack -> {
            PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
            return stack.getItem() == Items.item("splash_potion") && contents != null
                    && (contents.is(Potions.HEALING) || contents.is(Potions.STRONG_HEALING));
        });
    }

    private static void spare(AiPlayer player, Inventory inventory) {
        ItemStack held = player.getMainHandItem();
        if (!IdleCare.breaking(held)) {
            return;
        }
        for (int slot = 0; slot < MAIN; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.getItem() == held.getItem() && !IdleCare.breaking(stack)) {
                inventory.setItem(inventory.getSelectedSlot(), stack.copy());
                inventory.setItem(slot, held.copy());
                return;
            }
        }
    }

    private static void charm(AiPlayer player, Inventory inventory) {
        if (player.getOffhandItem().has(DataComponents.DEATH_PROTECTION)) {
            return;
        }
        for (int slot = 0; slot < MAIN; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.has(DataComponents.DEATH_PROTECTION)) {
                ItemStack held = player.getOffhandItem();
                player.setItemSlot(EquipmentSlot.OFFHAND, stack.copy());
                inventory.setItem(slot, held.copy());
                return;
            }
        }
    }

    private static void guard(AiPlayer player, Inventory inventory) {
        if (!player.getOffhandItem().isEmpty()) {
            return;
        }
        for (int slot = 0; slot < MAIN; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.has(DataComponents.BLOCKS_ATTACKS)) {
                player.setItemSlot(EquipmentSlot.OFFHAND, stack.copy());
                inventory.setItem(slot, ItemStack.EMPTY);
                return;
            }
        }
    }

    private static double armor(ItemStack stack, EquipmentSlot slot) {
        double[] total = {0};
        stack.forEachModifier(slot, (attribute, modifier) -> {
            if (attribute.equals(Attributes.ARMOR)) {
                total[0] += modifier.amount();
            }
        });
        return total[0];
    }

    private static boolean hasFood(AiPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < MAIN; slot++) {
            if (inventory.getItem(slot).has(DataComponents.FOOD)) {
                return true;
            }
        }
        return false;
    }

    private static Trigger.Condition always() {
        return new Trigger.Condition("instinct", "", 16, 0, "self");
    }

    private static Trigger urgent(String name, Trigger.Condition condition) {
        return new Trigger(name, condition, List.of(new Trigger.Step("flee", "", 1, 0, 0, 0, "", false)), 72, 0);
    }

    private static Trigger reflex(String name, Trigger.Condition condition, String action, String item, int priority) {
        return new Trigger(name, condition, List.of(new Trigger.Step(action, item, 1, 0, 0, 0, "", false)), priority, 5);
    }
}
