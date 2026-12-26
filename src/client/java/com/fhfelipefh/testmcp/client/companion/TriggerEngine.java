package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.event.EventLog;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.Situation;
import com.fhfelipefh.testmcp.trigger.Trigger;
import com.fhfelipefh.testmcp.trigger.TriggerParser;
import com.fhfelipefh.testmcp.trigger.TriggerStore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TriggerEngine {

    private static final int CHECK_TICKS = 5;
    private static final int FAILURE_COOLDOWN_SECONDS = 30;
    private static final int TICKS_PER_SECOND = 20;

    public static final class Stats {
        private int fired;
        private int failed;
        private String last = "";

        public int fired() {
            return fired;
        }

        public int failed() {
            return failed;
        }

        public String last() {
            return last;
        }
    }

    private final TriggerStore store;
    private final EventLog events;
    private final Map<String, Stats> stats = new HashMap<>();
    private final Map<String, Long> blockedUntil = new HashMap<>();
    private ReflexTask reflex;
    private float ownerHealth = -1;
    private long now;

    public TriggerEngine(TriggerStore store, EventLog events) {
        this.store = store;
        this.events = events;
    }

    public TriggerStore store() {
        return store;
    }

    public Stats stats(String name) {
        return stats.getOrDefault(name, new Stats());
    }

    public String active() {
        return reflex == null ? "" : reflex.describe();
    }

    void cancel(AiPlayer player) {
        if (reflex != null) {
            reflex = null;
            if (player != null) {
                Walker.halt(player);
            }
        }
    }

    public void forget(String name, AiPlayer player) {
        if (reflex != null && reflex.trigger().name().equals(name)) {
            cancel(player);
        }
        stats.remove(name);
        blockedUntil.remove(name);
    }

    boolean tick(AiPlayer player) {
        if (++now % CHECK_TICKS == 0) {
            evaluate(player);
        }
        if (reflex == null) {
            return false;
        }
        ToolResult result;
        try {
            result = reflex.tick(player);
        } catch (RuntimeException exception) {
            result = ToolResult.fail(String.valueOf(exception.getMessage()));
        }
        if (result != null) {
            finish(player, result);
        }
        return true;
    }

    private void evaluate(AiPlayer player) {
        String world = player.level().getServer().getWorldData().getLevelName();
        List<Trigger> triggers = store.forWorld(world).stream()
                .sorted(Comparator.comparingInt(Trigger::priority).reversed()).toList();
        Situation situation = situation(player);
        ownerHealth = situation.ownerHealth();
        for (Trigger trigger : triggers) {
            if (reflex != null && trigger.priority() <= reflex.trigger().priority()) {
                return;
            }
            if (blockedUntil.getOrDefault(trigger.name(), 0L) > now) {
                continue;
            }
            boolean visual = trigger.when().type().equals(TriggerParser.ENTITY_VISIBLE);
            Entity seen = visual ? visible(player, trigger.when()) : null;
            if (visual ? seen != null : situation.matches(trigger.when())) {
                Walker.halt(player);
                player.stopUsingItem();
                reflex = new ReflexTask(trigger, seen);
                stats.computeIfAbsent(trigger.name(), ignored -> new Stats()).fired++;
                events.add("trigger", trigger.name() + " fired");
                announce(player, "testmcp.trigger.fired", trigger.name());
                return;
            }
        }
    }

    private void finish(AiPlayer player, ToolResult result) {
        Trigger trigger = reflex.trigger();
        Stats entry = stats.computeIfAbsent(trigger.name(), ignored -> new Stats());
        entry.last = result.text();
        int cooldown = trigger.cooldownSeconds();
        if (result.error()) {
            entry.failed++;
            cooldown = Math.max(cooldown, FAILURE_COOLDOWN_SECONDS);
            announce(player, "testmcp.trigger.failed", trigger.name());
        }
        events.add("trigger", trigger.name() + (result.error() ? " failed: " : " done: ") + result.text());
        blockedUntil.put(trigger.name(), now + (long) cooldown * TICKS_PER_SECOND);
        Walker.halt(player);
        reflex = null;
    }

    private static void announce(AiPlayer player, String key, String name) {
        ServerPlayer owner = Companion.owner(player.level().getServer());
        if (owner != null) {
            owner.sendOverlayMessage(Component.translatable(key, name));
        }
    }

    private static Entity visible(AiPlayer player, Trigger.Condition condition) {
        ServerPlayer owner = Companion.owner(player.level().getServer());
        LivingEntity center = "owner".equals(condition.around()) && owner != null && owner.level() == player.level()
                ? owner : player;
        return player.level().getEntities(player, center.getBoundingBox().inflate(condition.radius()),
                        entity -> entity instanceof LivingEntity living && living.isAlive()
                                && !(entity instanceof Player)
                                && (condition.target().equals(TriggerParser.HOSTILE) ? entity instanceof Enemy
                                : BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString()
                                .equals(condition.target()))
                                && center.distanceTo(entity) <= condition.radius()
                                && center.hasLineOfSight(entity)).stream()
                .min(Comparator.comparingDouble(player::distanceTo)).orElse(null);
    }

    private Situation situation(AiPlayer player) {
        ServerPlayer owner = Companion.owner(player.level().getServer());
        boolean sameLevel = owner != null && owner.level() == player.level();
        return new Situation(player.getHealth(), player.getFoodData().getFoodLevel(), Items.contents(player),
                player.getInventory().getFreeSlot() < 0, player.level().isDarkOutside(),
                sameLevel ? player.distanceTo(owner) : 0, owner == null ? -1 : owner.getHealth(),
                owner != null && owner.getHealth() < ownerHealth);
    }
}
