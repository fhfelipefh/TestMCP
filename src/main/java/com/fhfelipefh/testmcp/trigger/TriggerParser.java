package com.fhfelipefh.testmcp.trigger;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class TriggerParser {

    public static final String ENTITY_VISIBLE = "entity_visible";
    public static final String COMMAND = "command";
    public static final Set<String> CONDITIONS = Set.of(ENTITY_VISIBLE, "health_below", "food_below", "item_below",
            "inventory_full", "night", "owner_far", "owner_health_below", "owner_hurt", COMMAND,
            Schedule.AT_TIME, Schedule.EVERY);
    public static final String HOSTILE = "hostile";
    public static final Set<String> ACTIONS = Set.of("equip", "attack", "collect_drops", "give_owner", "eat",
            "flee", "goto_owner", "goto", "deposit", "say", "heal_owner", "fell", "mine", "collect", "craft", "portal", "fill_bucket", "take", "farm", "breed", "fish",
            "break", "use", "make",
            "build", "hunt", "follow", "store", "guard", "search", "sleep", "light");

    private static final Set<String> VALUED = Set.of("health_below", "food_below", "item_below",
            "owner_health_below", Schedule.AT_TIME, Schedule.EVERY);
    private static final Set<String> NEEDS_ITEM = Set.of("equip", "give_owner", "deposit", "mine", "collect",
            "craft", "fill_bucket", "take", "breed", "make", "hunt", "search");
    private static final Set<String> NEEDS_POSITION = Set.of("goto", "deposit", "take", "break", "use");
    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,32}");
    private static final int MAX_STEPS = 20;
    private static final int MAX_MESSAGE = 200;
    private static final int MAX_DATA = 20000;

    private TriggerParser() {
    }

    public static Trigger parse(JsonObject json) {
        String name = text(json, "name", "");
        require(NAME.matcher(name).matches(), "name must be 1 to 32 of a-z, 0-9, _ or -");
        require(json.has("when") && json.get("when").isJsonObject(), "when must be an object");
        require(json.has("do") && json.get("do").isJsonArray(), "do must be a list of actions");
        Trigger.Condition condition = condition(json.getAsJsonObject("when"));
        List<Trigger.Step> steps = new ArrayList<>();
        for (JsonElement element : json.getAsJsonArray("do")) {
            steps.add(step(element.getAsJsonObject(), condition));
        }
        require(!steps.isEmpty() && steps.size() <= MAX_STEPS, "do needs 1 to " + MAX_STEPS + " actions");
        return new Trigger(name, condition, List.copyOf(steps), Math.clamp(number(json, "priority", 0), 0, 100),
                Math.clamp(number(json, "cooldown_seconds", 5), 0, 3600));
    }

    private static Trigger.Condition condition(JsonObject json) {
        String type = text(json, "type", "");
        require(CONDITIONS.contains(type), "Unknown condition, use one of " + CONDITIONS);
        String raw = text(json, "target", "");
        String target = raw.equals(HOSTILE) ? raw : identifier(raw);
        String around = text(json, "around", "self");
        require(around.equals("self") || around.equals("owner"), "around is self or owner");
        require(!type.equals(ENTITY_VISIBLE) && !type.equals("item_below") || !target.isEmpty(),
                type + " needs target");
        require(!type.equals(ENTITY_VISIBLE) || !target.equals("minecraft:player"), "Players cannot be targeted");
        require(!VALUED.contains(type) || json.has("value"), type + " needs value");
        List<String> phrases = new ArrayList<>();
        if (json.has("phrases")) {
            json.getAsJsonArray("phrases").forEach(phrase -> phrases.add(Phrases.normalize(phrase.getAsString())));
        }
        phrases.removeIf(String::isEmpty);
        require(!type.equals(COMMAND) || !phrases.isEmpty() && phrases.size() <= MAX_STEPS,
                "command needs 1 to " + MAX_STEPS + " phrases");
        return new Trigger.Condition(type, target, Math.clamp(number(json, "radius", 16), 2, 32),
                number(json, "value", 0), around, phrases);
    }

    private static Trigger.Step step(JsonObject json, Trigger.Condition condition) {
        String action = text(json, "action", "");
        require(ACTIONS.contains(action), "Unknown action, use one of " + ACTIONS);
        String item = identifier(text(json, "item", ""));
        require(!NEEDS_ITEM.contains(action) || !item.isEmpty(), action + " needs item");
        String place = text(json, "place", "");
        require(!NEEDS_POSITION.contains(action) || !place.isEmpty()
                || json.has("x") && json.has("y") && json.has("z"), action + " needs x, y and z or place");
        require(!action.equals("attack") || condition.type().equals(ENTITY_VISIBLE),
                "attack only works with an entity_visible condition");
        String message = text(json, "message", "");
        require(!action.equals("say") || !message.isEmpty(), "say needs message");
        boolean spoken = json.has("count") && json.get("count").getAsString().equals(Phrases.NUMBER);
        int fallback = action.equals("fell") || action.equals("mine") || action.equals("collect")
                || action.equals("craft") || action.equals("breed") || action.equals("fish") || action.equals("make") || action.equals("hunt") ? 1
                : action.equals("follow") ? 60 : action.equals("guard") ? 10 : 2304;
        String data = text(json, "data", "");
        require(!action.equals("build") || !data.isEmpty() && data.length() <= MAX_DATA, "build needs data");
        return new Trigger.Step(action, item, spoken ? 0 : Math.clamp(number(json, "count", fallback), 1, 2304),
                number(json, "x", 0),
                number(json, "y", 0), number(json, "z", 0),
                message.substring(0, Math.min(message.length(), MAX_MESSAGE)),
                json.has("deliver") && json.get("deliver").getAsBoolean(),
                place.equals(Phrases.PLACE) ? place : Phrases.normalize(place), guard(json, "if"), guard(json, "while"), data);
    }

    private static Trigger.Condition guard(JsonObject step, String key) {
        if (!step.has(key)) {
            return null;
        }
        Trigger.Condition condition = condition(step.getAsJsonObject(key));
        require(!Set.of(ENTITY_VISIBLE, COMMAND, "owner_hurt").contains(condition.type()) && !Schedule.timed(condition),
                key + " only accepts state conditions");
        return condition;
    }

    private static String identifier(String id) {
        return id.isEmpty() || id.startsWith("{") || id.contains(":") ? id : "minecraft:" + id;
    }

    private static String text(JsonObject json, String key, String fallback) {
        return json.has(key) ? json.get(key).getAsString() : fallback;
    }

    private static int number(JsonObject json, String key, int fallback) {
        return json.has(key) ? json.get(key).getAsInt() : fallback;
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new IllegalArgumentException(message);
        }
    }
}
