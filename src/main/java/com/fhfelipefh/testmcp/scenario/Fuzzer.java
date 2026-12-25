package com.fhfelipefh.testmcp.scenario;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Random;

public final class Fuzzer {

    public static final List<String> TARGETS = List.of("block", "entity", "gui");
    private static final int MAX_ITERATIONS = 500;
    private static final int GROUND = -60;

    private Fuzzer() {
    }

    public static Scenario generate(String target, long seed, int iterations, List<String> candidates) {
        if (!TARGETS.contains(target)) {
            throw new IllegalArgumentException("Target must be one of " + TARGETS);
        }
        if (!target.equals("gui") && candidates.isEmpty()) {
            throw new IllegalArgumentException("Nothing registered in that namespace");
        }
        Random random = new Random(seed);
        JsonArray steps = new JsonArray();
        for (int i = 0; i < Math.clamp(iterations, 1, MAX_ITERATIONS); i++) {
            switch (target) {
                case "block" -> steps.add(command("setblock " + offset(random) + " " + GROUND + " " + offset(random)
                        + " " + pick(random, candidates)));
                case "entity" -> steps.add(command("summon " + pick(random, candidates) + " " + offset(random)
                        + " " + GROUND + " " + offset(random)));
                default -> steps.add(guiStep(random));
            }
            steps.add(waitStep(2));
        }
        steps.add(waitStep(40));
        JsonObject alive = new JsonObject();
        alive.addProperty("type", "player_alive");
        JsonObject assertion = new JsonObject();
        assertion.add("assert", alive);
        steps.add(assertion);
        JsonObject root = new JsonObject();
        root.addProperty("id", "fuzz-" + target + "-" + Math.abs(seed % 1_000_000_000L));
        root.addProperty("description", "Seeded " + target + " fuzzing, seed " + seed);
        root.addProperty("seed", seed);
        root.add("steps", steps);
        return ScenarioParser.parse(root.toString());
    }

    private static int offset(Random random) {
        return random.nextInt(-8, 9);
    }

    private static String pick(Random random, List<String> values) {
        return values.get(random.nextInt(values.size()));
    }

    private static JsonObject command(String text) {
        JsonObject step = new JsonObject();
        step.addProperty("command", text);
        return step;
    }

    private static JsonObject waitStep(int ticks) {
        JsonObject step = new JsonObject();
        step.addProperty("wait_ticks", ticks);
        return step;
    }

    private static JsonObject guiStep(Random random) {
        JsonObject arguments = new JsonObject();
        arguments.addProperty("x_fraction", random.nextDouble());
        arguments.addProperty("y_fraction", random.nextDouble());
        arguments.addProperty("button", random.nextInt(2));
        JsonObject step = new JsonObject();
        step.addProperty("action", "gui_click");
        step.add("args", arguments);
        return step;
    }
}
