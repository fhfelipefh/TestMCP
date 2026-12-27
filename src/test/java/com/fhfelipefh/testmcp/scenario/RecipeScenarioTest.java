package com.fhfelipefh.testmcp.scenario;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RecipeScenarioTest {

    private static final List<RecipeScenario.Entry> ENTRIES = List.of(
            new RecipeScenario.Entry("mod:ingot", "mod:ingot", List.of(Set.of("mod:ore"))),
            new RecipeScenario.Entry("minecraft:anvil", "minecraft:anvil",
                    List.of(Set.of("mod:core"), Set.of("minecraft:iron_ingot"))),
            new RecipeScenario.Entry("minecraft:stick", "minecraft:stick",
                    List.of(Set.of("minecraft:oak_planks", "mod:planks"))));

    @Test
    void keepsOwnAndModifiedRecipesOnly() {
        Scenario scenario = ScenarioParser.parse(RecipeScenario.json("mod", true, ENTRIES));
        assertEquals("mod-recipes-all", scenario.id());
        assertEquals(List.of("mod"), scenario.requiredMods());
        assertEquals(2, scenario.steps().size());
    }

    @Test
    void tagSlotsUseOneRepresentative() {
        assertEquals(List.of("minecraft:oak_planks"), ENTRIES.get(2).representatives());
    }

    @Test
    void unknownNamespaceFails() {
        assertThrows(IllegalArgumentException.class, () -> RecipeScenario.json("none", false, ENTRIES));
    }
}
