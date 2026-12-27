package com.fhfelipefh.testmcp.trigger;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class Demonstration {

    private record Seen(String tool, JsonObject arguments) {
    }

    private final String phrase;
    private final int x;
    private final int y;
    private final int z;
    private final List<Seen> seen = new ArrayList<>();

    public Demonstration(String phrase, int x, int y, int z) {
        this.phrase = phrase;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void gathered(String tool, String block, int count) {
        JsonObject arguments = new JsonObject();
        if (!block.isEmpty()) {
            arguments.addProperty("block", block);
        }
        arguments.addProperty("count", count);
        merge(tool, arguments);
    }

    public void hunted(String type) {
        JsonObject arguments = new JsonObject();
        arguments.addProperty("item", type);
        arguments.addProperty("count", 1);
        merge("hunt", arguments);
    }

    public void made(String item, int count) {
        JsonObject arguments = new JsonObject();
        arguments.addProperty("item", item);
        arguments.addProperty("count", count);
        merge("ai_make", arguments);
    }

    public void placed(int atX, int atY, int atZ, String block) {
        JsonObject placement = new JsonObject();
        placement.addProperty("x", atX);
        placement.addProperty("y", atY);
        placement.addProperty("z", atZ);
        placement.addProperty("block", block);
        if (!seen.isEmpty() && seen.getLast().tool().equals("ai_build")) {
            seen.getLast().arguments().getAsJsonArray("blocks").add(placement);
            return;
        }
        JsonArray blocks = new JsonArray();
        blocks.add(placement);
        JsonObject arguments = new JsonObject();
        arguments.add("blocks", blocks);
        seen.add(new Seen("ai_build", arguments));
    }

    public void used(int atX, int atY, int atZ) {
        seen.add(new Seen("ai_use", position(atX, atY, atZ)));
    }

    public void stored(boolean put, int atX, int atY, int atZ, String item, int count) {
        JsonObject arguments = position(atX, atY, atZ);
        arguments.addProperty("mode", put ? "put" : "take");
        arguments.addProperty("item", item);
        arguments.addProperty("count", count);
        seen.add(new Seen("ai_container", arguments));
    }

    public Optional<JsonObject> routine() {
        Recorder recorder = new Recorder();
        recorder.begin(phrase, x, y, z);
        int hunt = 0;
        for (Seen step : seen) {
            if (step.tool().equals("hunt")) {
                for (int index = 0; index < step.arguments().get("count").getAsInt(); index++) {
                    recorder.hunted(--hunt, step.arguments().get("item").getAsString());
                }
            } else {
                recorder.record(step.tool(), step.arguments());
            }
        }
        return recorder.routine();
    }

    private void merge(String tool, JsonObject arguments) {
        if (!seen.isEmpty() && seen.getLast().tool().equals(tool)
                && same(seen.getLast().arguments(), arguments, "block")
                && same(seen.getLast().arguments(), arguments, "item")) {
            JsonObject last = seen.getLast().arguments();
            last.addProperty("count", last.get("count").getAsInt() + arguments.get("count").getAsInt());
            return;
        }
        seen.add(new Seen(tool, arguments));
    }

    private static boolean same(JsonObject first, JsonObject second, String key) {
        return first.has(key) ? second.has(key) && first.get(key).equals(second.get(key)) : !second.has(key);
    }

    private static JsonObject position(int atX, int atY, int atZ) {
        JsonObject arguments = new JsonObject();
        arguments.addProperty("x", atX);
        arguments.addProperty("y", atY);
        arguments.addProperty("z", atZ);
        return arguments;
    }
}
