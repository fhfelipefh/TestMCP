package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.trigger.Schedule;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import java.nio.file.Path;
import com.fhfelipefh.testmcp.trigger.RoutineFile;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import com.fhfelipefh.testmcp.trigger.Phrases;
import java.util.stream.Stream;
import java.util.function.Consumer;
import java.util.concurrent.CompletableFuture;
import java.util.Deque;
import java.util.ArrayList;
import java.util.ArrayDeque;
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
    private static final int COMMAND_PRIORITY = -1;
    private static final int QUEUE_LIMIT = 8;
    private static final int DRESS_TICKS = 40;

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
    private final Deque<ReflexTask> suspended = new ArrayDeque<>();
    private final Deque<ReflexTask> asked = new ArrayDeque<>();
    private int localRuns;
    private final Schedule schedule = new Schedule();
    private long localSteps;
    private Consumer<String> failures = message -> {
    };
    private float ownerHealth = -1;
    private long now;

    private final Instincts instincts;
    private final PlaceStore places;
    private final ChestMemory memory;

    public TriggerEngine(TriggerStore store, EventLog events, Instincts instincts, PlaceStore places,
                         ChestMemory memory) {
        this.memory = memory;
        this.places = places;
        this.instincts = instincts;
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

    public void reportFailures(Consumer<String> listener) {
        failures = listener;
    }

    public int localRuns() {
        return localRuns;
    }

    public PlaceStore places() {
        return places;
    }

    public CompletableFuture<ToolResult> run(Trigger trigger, Phrases.Slots slots) {
        if (asked.size() >= QUEUE_LIMIT) {
            return CompletableFuture.completedFuture(ToolResult.fail("Too many routines waiting"));
        }
        ReflexTask task = new ReflexTask(trigger, null, slots, places, memory);
        asked.add(task);
        localRuns++;
        return task.outcome();
    }

    private void queue(Trigger trigger) {
        if (asked.size() < QUEUE_LIMIT) {
            asked.add(new ReflexTask(trigger, null, Phrases.Slots.NONE, places, memory));
            localRuns++;
        }
    }

    void cancel(AiPlayer player) {
        boolean stopped = reflex != null;
        List<ReflexTask> dropped = new ArrayList<>(suspended);
        dropped.addAll(asked);
        if (reflex != null) {
            dropped.add(reflex);
        }
        reflex = null;
        suspended.clear();
        asked.clear();
        dropped.forEach(task -> task.outcome().complete(ToolResult.fail("Stopped")));
        if (stopped && player != null) {
            Walker.halt(player);
        }
    }

    public String export(String world, Path directory, String file, String only) {
        return RoutineFile.write(directory, file, store.forWorld(world).stream()
                .filter(trigger -> only.isEmpty() || trigger.name().equals(only)).toList()).getFileName().toString();
    }

    public String load(String world, Path directory, String file, AiPlayer player) {
        List<Trigger> loaded = RoutineFile.read(directory, file);
        loaded.forEach(trigger -> {
            forget(trigger.name(), player);
            store.put(world, trigger);
        });
        List<String> missing = RoutineFile.places(loaded).stream()
                .filter(place -> !places.forWorld(world).containsKey(place)).toList();
        return loaded.size() + " routines loaded" + (missing.isEmpty() ? ""
                : ", missing places: " + String.join(", ", missing));
    }

    public long savedTokens(long perCall) {
        return localSteps * perCall;
    }

    public void forget(String name, AiPlayer player) {
        if (reflex != null && reflex.trigger().name().equals(name)) {
            cancel(player);
        }
        suspended.removeIf(task -> task.trigger().name().equals(name));
        asked.removeIf(task -> task.trigger().name().equals(name));
        stats.remove(name);
        blockedUntil.remove(name);
        schedule.forget(name);
    }

    private static int priority(Trigger trigger) {
        return trigger.command() ? COMMAND_PRIORITY : trigger.priority();
    }

    private void start(AiPlayer player, ReflexTask next) {
        Walker.halt(player);
        player.stopUsingItem();
        reflex = next;
        String name = next.trigger().name();
        stats.computeIfAbsent(name, ignored -> new Stats()).fired++;
        events.add("trigger", name + " fired");
        announce(player, "testmcp.trigger.fired", name);
    }

    ChestMemory memory() {
        return memory;
    }

    public Instincts instincts() {
        return instincts;
    }

    boolean tick(AiPlayer player) {
        if (now % DRESS_TICKS == 0) {
            instincts.dress(player);
        }
        if (++now % CHECK_TICKS == 0) {
            evaluate(player);
        }
        if (reflex == null && !asked.isEmpty()) {
            start(player, asked.poll());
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
        List<Trigger> triggers = Stream.concat(store.forWorld(world).stream(), instincts.reflexes(player).stream())
                .sorted(Comparator.comparingInt(TriggerEngine::priority).reversed()).toList();
        Situation situation = situation(player, ownerHealth);
        ownerHealth = situation.ownerHealth();
        for (Trigger trigger : triggers) {
            if (reflex != null && priority(trigger) <= priority(reflex.trigger())) {
                return;
            }
            if (blockedUntil.getOrDefault(trigger.name(), 0L) > now) {
                continue;
            }
            boolean visual = trigger.when().type().equals(TriggerParser.ENTITY_VISIBLE);
            Entity seen = visual ? visible(player, trigger.when()) : null;
            if (Schedule.timed(trigger.when())) {
                if (schedule.due(trigger.name(), trigger.when(), player.level().getOverworldClockTime(), now)) {
                    queue(trigger);
                }
                continue;
            }
            if (visual ? seen != null : situation.matches(trigger.when())) {
                if (reflex != null) {
                    suspended.push(reflex);
                }
                start(player, new ReflexTask(trigger, seen, Phrases.Slots.NONE, places, memory));
                return;
            }
        }
    }

    private void finish(AiPlayer player, ToolResult result) {
        Trigger trigger = reflex.trigger();
        Stats entry = stats.computeIfAbsent(trigger.name(), ignored -> new Stats());
        entry.last = result.text();
        int cooldown = trigger.cooldownSeconds();
        if (!result.error()) {
            localSteps += trigger.actions().size();
        }
        if (result.error()) {
            entry.failed++;
            cooldown = Math.max(cooldown, FAILURE_COOLDOWN_SECONDS);
            announce(player, "testmcp.trigger.failed", trigger.name());
            if (trigger.command()) {
                failures.accept("Routine " + trigger.name() + " failed at " + result.text());
            }
        }
        events.add("trigger", trigger.name() + (result.error() ? " failed: " : " done: ") + result.text());
        blockedUntil.put(trigger.name(), now + (long) cooldown * TICKS_PER_SECOND);
        Walker.halt(player);
        reflex.outcome().complete(result);
        reflex = suspended.poll();
        if (reflex != null) {
            reflex.resume();
        }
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

    static Situation situation(AiPlayer player, float previousHealth) {
        ServerPlayer owner = Companion.owner(player.level().getServer());
        boolean sameLevel = owner != null && owner.level() == player.level();
        return new Situation(player.getHealth(), player.getFoodData().getFoodLevel(), Items.contents(player),
                player.getInventory().getFreeSlot() < 0, player.level().isDarkOutside(),
                sameLevel ? player.distanceTo(owner) : 0, owner == null ? -1 : owner.getHealth(),
                owner != null && owner.getHealth() < previousHealth);
    }
}
