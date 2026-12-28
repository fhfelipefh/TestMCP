package com.fhfelipefh.testmcp.scenario;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class ScenarioParser {

    private static final Pattern SAFE_NAME = Pattern.compile("[a-z0-9_-]{1,64}");
    private static final int DEFAULT_TIMEOUT_TICKS = 200;

    private ScenarioParser() {
    }

    public static Scenario parse(String json) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            String id = safeName(root.get("id").getAsString());
            String description = root.has("description") ? root.get("description").getAsString() : "";
            List<String> mods = new ArrayList<>();
            if (root.has("requires_mods")) {
                root.getAsJsonArray("requires_mods").forEach(mod -> mods.add(mod.getAsString()));
            }
            long seed = root.has("seed") ? root.get("seed").getAsLong() : 1L;
            List<Scenario.Step> steps = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("steps")) {
                steps.add(step(element.getAsJsonObject()));
            }
            if (steps.isEmpty()) {
                throw new IllegalArgumentException("Scenario has no steps");
            }
            boolean natural = root.has("world") && root.get("world").getAsString().equals("normal");
            return new Scenario(id, description, List.copyOf(mods), seed, natural, List.copyOf(steps));
        } catch (JsonParseException | IllegalStateException | NullPointerException exception) {
            throw new IllegalArgumentException("Invalid scenario: " + exception.getMessage(), exception);
        }
    }

    private static String safeName(String name) {
        if (!SAFE_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Names use a-z, 0-9, _ and - only: " + name);
        }
        return name;
    }

    private static Scenario.Step step(JsonObject json) {
        if (json.has("command")) {
            return new Scenario.Step(Scenario.Kind.COMMAND, json.get("command").getAsString(), json, 0);
        }
        if (json.has("action")) {
            JsonObject arguments = json.has("args") ? json.getAsJsonObject("args") : new JsonObject();
            return new Scenario.Step(Scenario.Kind.ACTION, json.get("action").getAsString(), arguments, 0);
        }
        if (json.has("wait_ticks")) {
            return new Scenario.Step(Scenario.Kind.WAIT, "", json, json.get("wait_ticks").getAsInt());
        }
        if (json.has("assert")) {
            return new Scenario.Step(Scenario.Kind.ASSERT, "", json.getAsJsonObject("assert"), 0);
        }
        if (json.has("wait_for")) {
            int timeout = json.has("timeout_ticks") ? json.get("timeout_ticks").getAsInt() : DEFAULT_TIMEOUT_TICKS;
            return new Scenario.Step(Scenario.Kind.WAIT_FOR, "", json.getAsJsonObject("wait_for"), timeout);
        }
        if (json.has("screenshot")) {
            return new Scenario.Step(Scenario.Kind.SCREENSHOT, safeName(json.get("screenshot").getAsString()), json, 0);
        }
        throw new IllegalArgumentException("Unknown step " + json);
    }
}
