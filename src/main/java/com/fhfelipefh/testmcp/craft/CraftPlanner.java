package com.fhfelipefh.testmcp.craft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

public final class CraftPlanner {

    public enum Kind {
        TAKE, FELL, MINE, HUNT, REAP, SIFT, SMELT, CRAFT
    }

    public record Step(Kind kind, String item, int count, String detail) {
    }

    public record Recipe(int output, boolean table, boolean smelting, List<Set<String>> slots, String station) {

        public Recipe(int output, boolean table, boolean smelting, List<Set<String>> slots) {
            this(output, table, smelting, slots, "");
        }
    }

    public record Chest(String position, Map<String, Integer> items) {
    }

    public record World(Map<String, Integer> inventory, List<Chest> chests, boolean table, boolean furnace,
                        Set<String> stations) {

        public World(Map<String, Integer> inventory, List<Chest> chests, boolean table, boolean furnace) {
            this(inventory, chests, table, furnace, Set.of());
        }
    }

    private static final int MAX_DEPTH = 10;
    private static final int BUDGET = 4000;
    private static final String TABLE = "minecraft:crafting_table";
    private static final String FURNACE = "minecraft:furnace";
    private static final List<String> FUELS = List.of("minecraft:coal", "minecraft:charcoal", "minecraft:oak_planks",
            "minecraft:spruce_planks", "minecraft:birch_planks", "minecraft:jungle_planks",
            "minecraft:acacia_planks", "minecraft:dark_oak_planks", "minecraft:cherry_planks");
    private static final List<String> PICKAXES = List.of("minecraft:wooden_pickaxe", "minecraft:stone_pickaxe",
            "minecraft:iron_pickaxe", "minecraft:diamond_pickaxe", "minecraft:netherite_pickaxe");
    private static final Set<String> LOGS = Set.of("minecraft:oak_log", "minecraft:spruce_log",
            "minecraft:birch_log", "minecraft:jungle_log", "minecraft:acacia_log", "minecraft:dark_oak_log",
            "minecraft:cherry_log");

    private record Source(String block, int tier) {
    }

    private static final Map<String, Source> MINED = Map.ofEntries(
            Map.entry("minecraft:cobblestone", new Source("minecraft:stone", 0)),
            Map.entry("minecraft:coal", new Source("minecraft:coal_ore", 0)),
            Map.entry("minecraft:raw_iron", new Source("minecraft:iron_ore", 1)),
            Map.entry("minecraft:raw_copper", new Source("minecraft:copper_ore", 1)),
            Map.entry("minecraft:lapis_lazuli", new Source("minecraft:lapis_ore", 1)),
            Map.entry("minecraft:raw_gold", new Source("minecraft:gold_ore", 2)),
            Map.entry("minecraft:diamond", new Source("minecraft:diamond_ore", 2)),
            Map.entry("minecraft:redstone", new Source("minecraft:redstone_ore", 2)),
            Map.entry("minecraft:emerald", new Source("minecraft:emerald_ore", 2)),
            Map.entry("minecraft:quartz", new Source("minecraft:nether_quartz_ore", 0)),
            Map.entry("minecraft:netherrack", new Source("minecraft:netherrack", 0)),
            Map.entry("minecraft:obsidian", new Source("minecraft:obsidian", 3)),
            Map.entry("minecraft:soul_sand", new Source("minecraft:soul_sand", -1)),
            Map.entry("minecraft:clay_ball", new Source("minecraft:clay", -1)),
            Map.entry("minecraft:dandelion", new Source("minecraft:dandelion", -1)),
            Map.entry("minecraft:poppy", new Source("minecraft:poppy", -1)),
            Map.entry("minecraft:brown_mushroom", new Source("minecraft:brown_mushroom", -1)),
            Map.entry("minecraft:red_mushroom", new Source("minecraft:red_mushroom", -1)),
            Map.entry("minecraft:cactus", new Source("minecraft:cactus", -1)),
            Map.entry("minecraft:pumpkin", new Source("minecraft:pumpkin", -1)),
            Map.entry("minecraft:sand", new Source("minecraft:sand", -1)),
            Map.entry("minecraft:gravel", new Source("minecraft:gravel", -1)),
            Map.entry("minecraft:dirt", new Source("minecraft:dirt", -1)));

    private static final Map<String, String> DROPPED = Map.ofEntries(
            Map.entry("minecraft:leather", "minecraft:cow"),
            Map.entry("minecraft:beef", "minecraft:cow"),
            Map.entry("minecraft:porkchop", "minecraft:pig"),
            Map.entry("minecraft:chicken", "minecraft:chicken"),
            Map.entry("minecraft:feather", "minecraft:chicken"),
            Map.entry("minecraft:mutton", "minecraft:sheep"),
            Map.entry("minecraft:white_wool", "minecraft:sheep"),
            Map.entry("minecraft:string", "minecraft:spider"),
            Map.entry("minecraft:bone", "minecraft:skeleton"),
            Map.entry("minecraft:rotten_flesh", "minecraft:zombie"),
            Map.entry("minecraft:blaze_rod", "minecraft:blaze"),
            Map.entry("minecraft:ender_pearl", "minecraft:enderman"),
            Map.entry("minecraft:gunpowder", "minecraft:creeper"));

    public static final String RIPE = "ripe:";
    private static final Set<String> REAPED = Set.of("minecraft:wheat", "minecraft:sugar_cane", "minecraft:carrot",
            "minecraft:potato", "minecraft:beetroot", "minecraft:nether_wart", "minecraft:melon_slice");

    public static Set<String> prey() {
        return Set.copyOf(DROPPED.values());
    }

    private static final class State {
        private final Map<String, Integer> inventory = new LinkedHashMap<>();
        private final List<Map<String, Integer>> chests = new ArrayList<>();
        private final List<Step> steps = new ArrayList<>();
        private boolean table;
        private boolean furnace;
        private final Set<String> stations = new HashSet<>();

        private State copy() {
            State copy = new State();
            copy.inventory.putAll(inventory);
            chests.forEach(chest -> copy.chests.add(new LinkedHashMap<>(chest)));
            copy.steps.addAll(steps);
            copy.table = table;
            copy.furnace = furnace;
            copy.stations.addAll(stations);
            return copy;
        }
    }

    private final Function<String, List<Recipe>> recipes;
    private final Set<String> reachableBlocks;
    private List<Chest> chests = List.of();
    private int budget;

    public CraftPlanner(Function<String, List<Recipe>> recipes, Set<String> reachableBlocks) {
        this.recipes = recipes;
        this.reachableBlocks = reachableBlocks;
    }

    public static Set<String> gatherable() {
        Set<String> blocks = new HashSet<>(LOGS);
        MINED.values().forEach(source -> blocks.add(source.block()));
        return blocks;
    }

    public static Set<String> logs() {
        return LOGS;
    }

    public Optional<List<Step>> plan(String item, int count, World world) {
        State state = new State();
        state.inventory.putAll(world.inventory());
        chests = world.chests();
        chests.forEach(chest -> state.chests.add(new LinkedHashMap<>(chest.items())));
        state.table = world.table();
        state.furnace = world.furnace();
        state.stations.addAll(world.stations());
        budget = BUDGET;
        State done = need(state, item, count, new HashSet<>(), 0);
        return done == null ? Optional.empty() : Optional.of(done.steps);
    }

    private State need(State state, String item, int count, Set<String> visiting, int depth) {
        int held = Math.min(count, state.inventory.getOrDefault(item, 0));
        state.inventory.merge(item, -held, Integer::sum);
        int missing = count - held;
        for (int index = 0; index < state.chests.size() && missing > 0; index++) {
            int taken = Math.min(missing, state.chests.get(index).getOrDefault(item, 0));
            if (taken > 0) {
                state.chests.get(index).merge(item, -taken, Integer::sum);
                state.steps.add(new Step(Kind.TAKE, item, taken, chests.get(index).position()));
                missing -= taken;
            }
        }
        if (missing <= 0) {
            return state;
        }
        if (depth > MAX_DEPTH || --budget < 0 || !visiting.add(item)) {
            return null;
        }
        State result = gather(state, item, missing, visiting, depth);
        if (result == null) {
            for (Recipe recipe : recipes.apply(item)) {
                result = make(state.copy(), item, missing, recipe, visiting, depth);
                if (result != null) {
                    break;
                }
            }
        }
        visiting.remove(item);
        return result;
    }

    private State gather(State state, String item, int count, Set<String> visiting, int depth) {
        if (LOGS.contains(item) && reachableBlocks.contains(item)) {
            State next = state.copy();
            next.steps.add(new Step(Kind.FELL, item, count, ""));
            return next;
        }
        if (REAPED.contains(item) && reachableBlocks.contains(RIPE + item)) {
            State next = state.copy();
            next.steps.add(new Step(Kind.REAP, item, count, ""));
            return next;
        }
        if (item.equals("minecraft:flint") && (reachableBlocks.contains("minecraft:gravel")
                || state.inventory.getOrDefault("minecraft:gravel", 0) > 0)) {
            State next = state.copy();
            next.steps.add(new Step(Kind.SIFT, item, count, ""));
            return next;
        }
        String mob = DROPPED.get(item);
        if (mob != null && reachableBlocks.contains(mob)) {
            State next = state.copy();
            next.steps.add(new Step(Kind.HUNT, item, count, mob));
            return next;
        }
        Source source = MINED.get(item);
        if (source == null || !reachableBlocks.contains(source.block())) {
            return null;
        }
        State next = state.copy();
        if (source.tier() >= 0 && !hasPickaxe(next, source.tier())) {
            String pickaxe = PICKAXES.get(source.tier());
            next = need(next, pickaxe, 1, visiting, depth + 1);
            if (next == null) {
                return null;
            }
            next.inventory.merge(pickaxe, 1, Integer::sum);
        }
        next.steps.add(new Step(Kind.MINE, item, count, source.block()));
        return next;
    }

    private static boolean hasPickaxe(State state, int tier) {
        return PICKAXES.subList(tier, PICKAXES.size()).stream()
                .anyMatch(pickaxe -> state.inventory.getOrDefault(pickaxe, 0) > 0);
    }

    private State make(State state, String item, int count, Recipe recipe, Set<String> visiting, int depth) {
        int times = (count + recipe.output() - 1) / recipe.output();
        Map<Set<String>, Integer> needed = new LinkedHashMap<>();
        recipe.slots().forEach(slot -> needed.merge(slot, times, Integer::sum));
        String input = "";
        for (Map.Entry<Set<String>, Integer> entry : needed.entrySet()) {
            Map.Entry<String, State> chosen = any(state, entry.getKey(), entry.getValue(), visiting, depth);
            if (chosen == null) {
                return null;
            }
            input = chosen.getKey();
            state = chosen.getValue();
        }
        if (recipe.smelting()) {
            state = station(state, FURNACE, state.furnace, visiting, depth);
            if (state == null) {
                return null;
            }
            state.furnace = true;
            state = fuel(state, times, visiting, depth);
            if (state == null) {
                return null;
            }
            state.steps.add(new Step(Kind.SMELT, item, times, input));
        } else if (!recipe.station().isEmpty()) {
            state = station(state, recipe.station(), state.stations.contains(recipe.station()), visiting, depth);
            if (state == null) {
                return null;
            }
            state.stations.add(recipe.station());
            state.steps.add(new Step(Kind.CRAFT, item, times * recipe.output(), recipe.station()));
        } else {
            if (recipe.table()) {
                state = station(state, TABLE, state.table, visiting, depth);
                if (state == null) {
                    return null;
                }
                state.table = true;
            }
            state.steps.add(new Step(Kind.CRAFT, item, times * recipe.output(), ""));
        }
        state.inventory.merge(item, times * recipe.output() - count, Integer::sum);
        return state;
    }

    private State station(State state, String block, boolean present, Set<String> visiting, int depth) {
        if (present) {
            return state;
        }
        return need(state, block, 1, visiting, depth + 1);
    }

    private State fuel(State state, int items, Set<String> visiting, int depth) {
        for (String fuel : ordered(state, FUELS)) {
            int amount = fuel.endsWith("coal") ? (items + 7) / 8 : (items * 2 + 2) / 3;
            State next = need(state.copy(), fuel, amount, visiting, depth + 1);
            if (next != null) {
                return next;
            }
        }
        return null;
    }

    private Map.Entry<String, State> any(State state, Set<String> options, int count, Set<String> visiting,
                                         int depth) {
        for (String option : ordered(state, options.stream().sorted().toList())) {
            State next = need(state.copy(), option, count, visiting, depth + 1);
            if (next != null) {
                return Map.entry(option, next);
            }
        }
        return null;
    }

    private static List<String> ordered(State state, List<String> options) {
        return options.stream().sorted(Comparator.comparingInt((String option) -> {
            if (state.inventory.getOrDefault(option, 0) > 0) {
                return 0;
            }
            if (state.chests.stream().anyMatch(chest -> chest.getOrDefault(option, 0) > 0)) {
                return 1;
            }
            if (state.inventory.getOrDefault(option.replace("_planks", "_log"), 0) > 0 && option.endsWith("_planks")) {
                return 2;
            }
            return option.startsWith("minecraft:oak_") || option.equals("minecraft:cobblestone") ? 3 : 4;
        })).toList();
    }
}
