package com.fhfelipefh.testmcp.blueprint;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public record Decoration(Side front, Side back, boolean waxed, List<Layer> layers, String command,
                         boolean automatic, List<Stored> contents) {

    public static final String PLAIN_COLOR = "black";

    private static final int LINES = 4;
    private static final int LINE_LENGTH = 384;
    private static final int MAX_LAYERS = 16;
    private static final int MAX_SLOTS = 54;
    private static final int MAX_NESTING = 8;
    private static final Set<String> COLORS = Set.of("white", "orange", "magenta", "light_blue", "yellow", "lime",
            "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");

    public record Side(List<String> lines, String color, boolean glowing) {

        public static final Side BLANK = new Side(List.of("", "", "", ""), PLAIN_COLOR, false);

        public Side {
            lines = List.copyOf(lines);
        }

        public boolean written() {
            return lines.stream().anyMatch(line -> !line.isEmpty());
        }
    }

    public record Layer(String pattern, String color) {
    }

    public Decoration(Side front, Side back, boolean waxed, List<Layer> layers) {
        this(front, back, waxed, layers, "", false, List.of());
    }

    public Decoration(String command, boolean automatic) {
        this(Side.BLANK, Side.BLANK, false, List.of(), command, automatic, List.of());
    }

    public Decoration(List<Stored> contents) {
        this(Side.BLANK, Side.BLANK, false, List.of(), "", false, contents);
    }

    public record Stored(int slot, String item, int count) {
    }

    public static boolean commandBlock(String state) {
        return Schematic.block(state).endsWith("command_block");
    }

    public static final Decoration NONE = new Decoration(Side.BLANK, Side.BLANK, false, List.of());

    public Decoration {
        layers = List.copyOf(layers);
        contents = List.copyOf(contents);
    }

    public static boolean sign(String state) {
        return Schematic.block(state).endsWith("_sign");
    }

    public static boolean banner(String state) {
        return Schematic.block(state).endsWith("_banner");
    }

    public static Decoration read(String state, Object data) {
        if (!(data instanceof Map<?, ?> values)) {
            return NONE;
        }
        if (sign(state)) {
            Side front = values.containsKey("front_text") ? side(values.get("front_text")) : legacy(values);
            return new Decoration(front, side(values.get("back_text")), truth(values.get("is_waxed")), List.of());
        }
        if (banner(state)) {
            Object patterns = values.containsKey("patterns") ? values.get("patterns") : values.get("Patterns");
            return new Decoration(Side.BLANK, Side.BLANK, false, layers(patterns));
        }
        if (commandBlock(state)) {
            String command = values.get("Command") instanceof String text ? text : "";
            boolean automatic = truth(values.get("auto"));
            return command.isEmpty() && !automatic ? NONE : new Decoration(command, automatic);
        }
        if (values.get("Items") instanceof List<?> entries && !entries.isEmpty()) {
            List<Stored> stored = stored(entries);
            return stored.isEmpty() ? NONE : new Decoration(stored);
        }
        return NONE;
    }

    public Map<String, Object> write(String state, int x, int y, int z) {
        Map<String, Object> data = new LinkedHashMap<>();
        String block = Schematic.block(state);
        if (commandBlock(state)) {
            data.put("id", "minecraft:command_block");
            data.put("x", x);
            data.put("y", y);
            data.put("z", z);
            data.put("Command", command);
            data.put("auto", flag(automatic));
            return data;
        }
        if (!contents.isEmpty()) {
            data.put("id", block.endsWith("_shulker_box") ? "minecraft:shulker_box" : block);
            data.put("x", x);
            data.put("y", y);
            data.put("z", z);
            data.put("Items", contents.stream().map(stored -> {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("Slot", (byte) stored.slot());
                entry.put("id", stored.item());
                entry.put("count", stored.count());
                return entry;
            }).toList());
            return data;
        }
        data.put("id", banner(state) ? "minecraft:banner"
                : block.endsWith("_hanging_sign") ? "minecraft:hanging_sign" : "minecraft:sign");
        data.put("x", x);
        data.put("y", y);
        data.put("z", z);
        if (banner(state)) {
            data.put("patterns", layers.stream().map(layer -> {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("pattern", layer.pattern());
                entry.put("color", layer.color());
                return entry;
            }).toList());
        } else {
            data.put("front_text", compound(front));
            data.put("back_text", compound(back));
            data.put("is_waxed", flag(waxed));
        }
        return data;
    }

    public Map<String, Integer> materials() {
        Map<String, Integer> materials = new TreeMap<>();
        for (Side side : List.of(front, back)) {
            if (side.written() && !side.color().equals(PLAIN_COLOR)) {
                materials.merge(dye(side.color()), 1, Integer::sum);
            }
            if (side.written() && side.glowing()) {
                materials.merge("minecraft:glow_ink_sac", 1, Integer::sum);
            }
        }
        if (waxed) {
            materials.merge("minecraft:honeycomb", 1, Integer::sum);
        }
        layers.forEach(layer -> materials.merge(dye(layer.color()), 1, Integer::sum));
        contents.forEach(stored -> materials.merge(stored.item(), stored.count(), Integer::sum));
        return materials;
    }

    public static String dye(String color) {
        return "minecraft:" + color + "_dye";
    }

    private static byte flag(boolean value) {
        return (byte) (value ? 1 : 0);
    }

    private static Map<String, Object> compound(Side side) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("messages", side.lines());
        values.put("color", side.color());
        values.put("has_glowing_text", flag(side.glowing()));
        return values;
    }

    private static boolean truth(Object value) {
        return value instanceof Number number && number.intValue() != 0;
    }

    private static String color(Object value, String fallback) {
        String color = value instanceof String text ? text : fallback;
        return COLORS.contains(color) ? color : fallback;
    }

    private static Side side(Object value) {
        if (!(value instanceof Map<?, ?> values) || !(values.get("messages") instanceof List<?> messages)) {
            return Side.BLANK;
        }
        List<String> lines = new ArrayList<>();
        for (int line = 0; line < LINES; line++) {
            lines.add(line < messages.size() ? line(messages.get(line)) : "");
        }
        return new Side(lines, color(values.get("color"), PLAIN_COLOR), truth(values.get("has_glowing_text")));
    }

    private static Side legacy(Map<?, ?> values) {
        List<String> lines = new ArrayList<>();
        for (int line = 1; line <= LINES; line++) {
            lines.add(line(values.get("Text" + line)));
        }
        return new Side(lines, color(values.get("Color"), PLAIN_COLOR), truth(values.get("GlowingText")));
    }

    private static String line(Object message) {
        StringBuilder text = new StringBuilder();
        plain(message, text, 0);
        return text.substring(0, Math.min(text.length(), LINE_LENGTH));
    }

    private static void plain(Object message, StringBuilder text, int depth) {
        if (depth > MAX_NESTING || text.length() > LINE_LENGTH) {
            return;
        }
        if (message instanceof String value) {
            JsonElement json = json(value);
            if (json == null) {
                text.append(value);
            } else {
                plain(unwrapped(json, depth), text, depth + 1);
            }
        } else if (message instanceof List<?> parts) {
            parts.forEach(part -> plain(part, text, depth + 1));
        } else if (message instanceof Map<?, ?> values) {
            Object own = values.containsKey("text") ? values.get("text") : values.get("");
            if (own != null) {
                plain(own, text, depth + 1);
            }
            if (values.get("extra") != null) {
                plain(values.get("extra"), text, depth + 1);
            }
        }
    }

    private static JsonElement json(String value) {
        if (!value.startsWith("{") && !value.startsWith("\"")) {
            return null;
        }
        try {
            JsonElement parsed = JsonParser.parseString(value);
            boolean component = parsed.isJsonObject()
                    && (parsed.getAsJsonObject().has("text") || parsed.getAsJsonObject().has("extra"));
            return component || parsed.isJsonPrimitive() ? parsed : null;
        } catch (JsonParseException exception) {
            return null;
        }
    }

    private static Object unwrapped(JsonElement json, int depth) {
        if (depth > MAX_NESTING) {
            return "";
        }
        if (json.isJsonPrimitive()) {
            return json.getAsString();
        }
        if (json.isJsonArray()) {
            return json.getAsJsonArray().asList().stream().map(part -> unwrapped(part, depth + 1)).toList();
        }
        Map<String, Object> values = new LinkedHashMap<>();
        if (json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject();
            for (String key : List.of("text", "extra")) {
                if (object.has(key)) {
                    values.put(key, unwrapped(object.get(key), depth + 1));
                }
            }
        }
        return values;
    }

    private static List<Stored> stored(List<?> entries) {
        List<Stored> stored = new ArrayList<>();
        for (Object entry : entries) {
            if (stored.size() < MAX_SLOTS && entry instanceof Map<?, ?> values
                    && values.get("id") instanceof String item && values.get("Slot") instanceof Number slot
                    && item.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
                Object count = values.containsKey("count") ? values.get("count") : values.get("Count");
                stored.add(new Stored(slot.intValue() & 0xff, item,
                        count instanceof Number number ? Math.clamp(number.intValue(), 1, 99) : 1));
            }
        }
        return stored;
    }

    private static List<Layer> layers(Object value) {
        List<Layer> layers = new ArrayList<>();
        if (value instanceof List<?> entries) {
            for (Object entry : entries) {
                if (layers.size() < MAX_LAYERS && entry instanceof Map<?, ?> values
                        && values.get("pattern") instanceof String pattern
                        && values.get("color") instanceof String color && COLORS.contains(color)
                        && pattern.matches("[a-z0-9_.-]+(:[a-z0-9_./-]+)?")) {
                    layers.add(new Layer(pattern.contains(":") ? pattern : "minecraft:" + pattern, color));
                }
            }
        }
        return layers;
    }
}
