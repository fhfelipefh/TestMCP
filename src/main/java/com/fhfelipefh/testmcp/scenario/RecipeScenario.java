package com.fhfelipefh.testmcp.scenario;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public final class RecipeScenario {

    public record Entry(String id, String result, List<Set<String>> slots) {

        public boolean concerns(String namespace) {
            String prefix = namespace + ":";
            return id.startsWith(prefix) || result.startsWith(prefix)
                    || slots.stream().anyMatch(slot -> slot.stream().allMatch(item -> item.startsWith(prefix)));
        }

        public List<String> representatives() {
            Set<String> chosen = new LinkedHashSet<>();
            for (Set<String> slot : slots) {
                if (slot.stream().noneMatch(chosen::contains)) {
                    chosen.add(new TreeSet<>(slot).first());
                }
            }
            return new ArrayList<>(new TreeSet<>(chosen));
        }
    }

    private RecipeScenario() {
    }

    public static String id(String namespace) {
        return namespace.replaceAll("[^a-z0-9_-]", "_") + "-recipes-all";
    }

    public static int count(String namespace, List<Entry> entries) {
        return (int) entries.stream().filter(entry -> entry.concerns(namespace)).count();
    }

    public static String json(String namespace, boolean requiresMod, List<Entry> entries) {
        JsonArray steps = new JsonArray();
        entries.stream().filter(entry -> entry.concerns(namespace))
                .sorted(Comparator.comparing(Entry::id)).forEach(entry -> {
                    JsonObject check = new JsonObject();
                    check.addProperty("type", "recipe");
                    check.addProperty("item", entry.result());
                    JsonArray ingredients = new JsonArray();
                    entry.representatives().forEach(ingredients::add);
                    check.add("ingredients", ingredients);
                    JsonObject step = new JsonObject();
                    step.add("assert", check);
                    steps.add(step);
                });
        if (steps.isEmpty()) {
            throw new IllegalArgumentException("No recipes of " + namespace);
        }
        JsonObject root = new JsonObject();
        root.addProperty("id", id(namespace));
        root.addProperty("description", namespace + ": " + steps.size() + " recipes");
        if (requiresMod) {
            JsonArray mods = new JsonArray();
            mods.add(namespace);
            root.add("requires_mods", mods);
        }
        root.add("steps", steps);
        return new GsonBuilder().setPrettyPrinting().create().toJson(root);
    }
}
