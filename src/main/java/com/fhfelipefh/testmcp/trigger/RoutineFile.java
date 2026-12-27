package com.fhfelipefh.testmcp.trigger;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

public final class RoutineFile {

    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    private RoutineFile() {
    }

    public static Path write(Path directory, String name, List<Trigger> triggers) {
        if (triggers.isEmpty()) {
            throw new IllegalArgumentException("No routines to export");
        }
        JsonArray routines = new JsonArray();
        triggers.forEach(trigger -> routines.add(json(trigger)));
        JsonObject root = new JsonObject();
        root.add("routines", routines);
        Path file = file(directory, name);
        try {
            Files.createDirectories(directory);
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return file;
    }

    public static List<Trigger> read(Path directory, String name) {
        Path file = file(directory, name);
        if (!Files.exists(file)) {
            throw new IllegalArgumentException("No such file " + file.getFileName());
        }
        try {
            List<Trigger> triggers = new ArrayList<>();
            for (JsonElement element : JsonParser.parseString(Files.readString(file)).getAsJsonObject()
                    .getAsJsonArray("routines")) {
                triggers.add(TriggerParser.parse(element.getAsJsonObject()));
            }
            return triggers;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } catch (JsonParseException | IllegalStateException | NullPointerException exception) {
            throw new IllegalArgumentException("Invalid routine file", exception);
        }
    }

    public static Set<String> places(List<Trigger> triggers) {
        Set<String> places = new TreeSet<>();
        triggers.forEach(trigger -> trigger.actions().stream().map(Trigger.Step::place)
                .filter(place -> !place.isEmpty() && !place.equals(Phrases.PLACE)).forEach(places::add));
        return places;
    }

    private static Path file(Path directory, String name) {
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("File names use a-z, 0-9, _ and - only");
        }
        return directory.resolve(name + ".json");
    }

    private static JsonObject json(Trigger trigger) {
        JsonObject json = new JsonObject();
        json.addProperty("name", trigger.name());
        json.add("when", condition(trigger.when()));
        JsonArray steps = new JsonArray();
        trigger.actions().forEach(step -> steps.add(step(step)));
        json.add("do", steps);
        json.addProperty("priority", trigger.priority());
        json.addProperty("cooldown_seconds", trigger.cooldownSeconds());
        return json;
    }

    private static JsonObject condition(Trigger.Condition condition) {
        JsonObject json = new JsonObject();
        json.addProperty("type", condition.type());
        json.addProperty("target", condition.target());
        json.addProperty("radius", condition.radius());
        json.addProperty("value", condition.value());
        json.addProperty("around", condition.around() == null ? "self" : condition.around());
        if (!condition.phrases().isEmpty()) {
            JsonArray phrases = new JsonArray();
            condition.phrases().forEach(phrases::add);
            json.add("phrases", phrases);
        }
        return json;
    }

    private static JsonObject step(Trigger.Step step) {
        JsonObject json = new JsonObject();
        json.addProperty("action", step.action());
        json.addProperty("item", step.item());
        if (step.count() == 0) {
            json.addProperty("count", Phrases.NUMBER);
        } else {
            json.addProperty("count", step.count());
        }
        if (step.place().isEmpty()) {
            json.addProperty("x", step.x());
            json.addProperty("y", step.y());
            json.addProperty("z", step.z());
        } else {
            json.addProperty("place", step.place());
        }
        json.addProperty("message", step.message());
        json.addProperty("deliver", step.deliver());
        if (!step.data().isEmpty()) {
            json.addProperty("data", step.data());
        }
        if (step.only() != null) {
            json.add("if", condition(step.only()));
        }
        if (step.loop() != null) {
            json.add("while", condition(step.loop()));
        }
        return json;
    }
}
