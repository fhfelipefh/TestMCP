package com.fhfelipefh.testmcp.trigger;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

public class Recorder {

    private static final Set<String> UNSUPPORTED = Set.of("ai_build", "ai_attack", "ai_follow");
    private static final int MAX_NAME = 32;

    private final List<JsonObject> steps = new ArrayList<>();
    private String request = "";
    private int skipped;
    private boolean open;

    public synchronized void begin(String text) {
        steps.clear();
        skipped = 0;
        request = text;
        open = true;
    }

    public synchronized void record(String tool, JsonObject arguments) {
        if (tool.equals("reply_request")) {
            open = false;
        }
        if (!open) {
            return;
        }
        if (UNSUPPORTED.contains(tool)) {
            skipped++;
            return;
        }
        switch (tool) {
            case "ai_goto" -> add("goto", arguments);
            case "ai_fell" -> add("fell", arguments);
            case "ai_mine" -> rename("mine", arguments, "block");
            case "ai_collect" -> rename("collect", arguments, "block");
            case "ai_craft" -> add("craft", arguments);
            case "ai_portal" -> add("portal", arguments);
            case "ai_farm" -> add("farm", arguments);
            case "ai_break" -> add("break", arguments);
            case "ai_use" -> {
                if (arguments.has("x")) {
                    add("use", arguments);
                } else {
                    skipped++;
                }
            }
            case "ai_fish" -> add("fish", arguments);
            case "ai_breed" -> {
                JsonObject copy = arguments.deepCopy();
                if (copy.has("pairs")) {
                    copy.add("count", copy.remove("pairs"));
                }
                rename("breed", copy, "animal");
            }
            case "ai_fill_bucket" -> rename("fill_bucket", arguments, "fluid");
            case "ai_give" -> {
                add("goto_owner", new JsonObject());
                add("give_owner", arguments);
            }
            case "ai_container" -> {
                String mode = arguments.has("mode") ? arguments.get("mode").getAsString() : "read";
                if (mode.equals("put") || mode.equals("take")) {
                    add(mode.equals("put") ? "deposit" : "take", arguments);
                }
            }
            default -> {
            }
        }
    }

    public synchronized int skipped() {
        return skipped;
    }

    public synchronized Optional<JsonObject> routine() {
        String phrase = Phrases.normalize(request);
        if (steps.isEmpty() || phrase.isEmpty()) {
            return Optional.empty();
        }
        OptionalInt number = Phrases.number(phrase);
        boolean variable = false;
        JsonArray actions = new JsonArray();
        for (JsonObject step : steps) {
            JsonObject copy = step.deepCopy();
            if (number.isPresent() && copy.has("count") && copy.get("count").getAsInt() == number.getAsInt()) {
                copy.addProperty("count", Phrases.NUMBER);
                variable = true;
            }
            actions.add(copy);
        }
        if (variable) {
            phrase = phrase.replaceFirst("(?<![0-9])" + number.getAsInt() + "(?![0-9])", "{n}");
        }
        String name = phrase.replace("{n}", "n").replace(' ', '_');
        JsonObject when = new JsonObject();
        when.addProperty("type", TriggerParser.COMMAND);
        JsonArray phrases = new JsonArray();
        phrases.add(phrase);
        when.add("phrases", phrases);
        JsonObject routine = new JsonObject();
        routine.addProperty("name", name.substring(0, Math.min(name.length(), MAX_NAME)));
        routine.add("when", when);
        routine.add("do", actions);
        return Optional.of(routine);
    }

    private void rename(String action, JsonObject arguments, String from) {
        JsonObject copy = arguments.deepCopy();
        if (copy.has(from)) {
            copy.add("item", copy.remove(from));
        }
        add(action, copy);
    }

    private void add(String action, JsonObject arguments) {
        JsonObject step = arguments.deepCopy();
        step.remove("mode");
        step.addProperty("action", action);
        steps.add(step);
    }
}
