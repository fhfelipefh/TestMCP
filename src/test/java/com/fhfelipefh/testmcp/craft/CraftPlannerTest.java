package com.fhfelipefh.testmcp.craft;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CraftPlannerTest {

    private static final Set<String> PLANKS = Set.of("minecraft:oak_planks", "minecraft:birch_planks");

    private static final Map<String, List<CraftPlanner.Recipe>> RECIPES = Map.of(
            "minecraft:oak_planks", List.of(recipe(4, false, false, Set.of("minecraft:oak_log"))),
            "minecraft:birch_planks", List.of(recipe(4, false, false, Set.of("minecraft:birch_log"))),
            "minecraft:stick", List.of(recipe(4, false, false, PLANKS, PLANKS)),
            "minecraft:crafting_table", List.of(recipe(1, false, false, PLANKS, PLANKS, PLANKS, PLANKS)),
            "minecraft:iron_ingot", List.of(recipe(1, false, true, Set.of("minecraft:raw_iron"))),
            "minecraft:iron_pickaxe", List.of(recipe(1, true, false, Set.of("minecraft:iron_ingot"),
                    Set.of("minecraft:iron_ingot"), Set.of("minecraft:iron_ingot"), Set.of("minecraft:stick"),
                    Set.of("minecraft:stick"))));

    private static CraftPlanner.Recipe recipe(int output, boolean table, boolean smelting, Set<?>... slots) {
        return new CraftPlanner.Recipe(output, table, smelting, List.of(slots).stream()
                .map(slot -> slot.stream().map(String::valueOf).collect(Collectors.toSet()))
                .toList());
    }

    private final CraftPlanner planner = new CraftPlanner(item -> RECIPES.getOrDefault(item, List.of()),
            Set.of("minecraft:oak_log"));

    @Test
    void usesChestsAndSmeltsRawIron() {
        CraftPlanner.Chest chest = new CraftPlanner.Chest("1, 2, 3",
                Map.of("minecraft:raw_iron", 3, "minecraft:coal", 1));
        List<CraftPlanner.Step> steps = planner.plan("minecraft:iron_pickaxe", 1,
                new CraftPlanner.World(Map.of("minecraft:birch_log", 3), List.of(chest), true, true)).orElseThrow();
        assertTrue(steps.stream().anyMatch(step -> step.kind() == CraftPlanner.Kind.TAKE));
        assertTrue(steps.stream().anyMatch(step -> step.kind() == CraftPlanner.Kind.SMELT && step.count() == 3));
        assertTrue(steps.stream().noneMatch(step -> step.kind() == CraftPlanner.Kind.FELL));
        assertEquals("minecraft:iron_pickaxe", steps.getLast().item());
    }

    @Test
    void impossibleWhenNothingProvidesIron() {
        assertTrue(planner.plan("minecraft:iron_pickaxe", 1,
                new CraftPlanner.World(Map.of(), List.of(), true, true)).isEmpty());
    }

    @Test
    void fellsWhenThereAreNoLogs() {
        List<CraftPlanner.Step> steps = planner.plan("minecraft:stick", 4,
                new CraftPlanner.World(Map.of(), List.of(), false, false)).orElseThrow();
        assertEquals(CraftPlanner.Kind.FELL, steps.getFirst().kind());
    }
}
