package com.fhfelipefh.testmcp.blueprint;

import java.util.function.IntFunction;
import java.util.HashMap;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

public final class SchematicFiles {

    public static final List<String> EXTENSIONS = List.of(".litematic", ".schem", ".nbt", ".schematic",
            ".mcstructure");

    private static final int LITEMATIC_VERSION = 6;
    private static final int MAX_DISPLAYS = 256;

    private SchematicFiles() {
    }

    public static Schematic read(InputStream source, String fileName) throws IOException {
        return read(source, fileName, id -> null);
    }

    public static Schematic read(InputStream source, String fileName, IntFunction<String> legacy) throws IOException {
        Map<String, Object> root = fileName.endsWith(".mcstructure") ? Nbt.readLittleEndian(source) : Nbt.read(source);
        try {
            if (fileName.endsWith(".schematic")) {
                return classic(root, legacy);
            }
            if (fileName.endsWith(".mcstructure")) {
                return bedrock(root);
            }
            if (fileName.endsWith(".litematic")) {
                return litematic(root);
            }
            if (fileName.endsWith(".schem")) {
                return sponge(root);
            }
            if (fileName.endsWith(".nbt")) {
                return structure(root);
            }
        } catch (ClassCastException | NullPointerException | IndexOutOfBoundsException exception) {
            throw new IOException("Damaged or unsupported file " + fileName);
        }
        throw new IOException("Use a " + String.join(", ", EXTENSIONS) + " file");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    private static List<?> list(Object value) {
        return (List<?>) value;
    }

    private static int number(Object value) {
        return ((Number) value).intValue();
    }

    private static String state(Object entry) {
        Map<String, Object> values = map(entry);
        String name = (String) values.get("Name");
        if (values.get("Properties") == null) {
            return name;
        }
        StringJoiner properties = new StringJoiner(",", "[", "]");
        new TreeMap<>(map(values.get("Properties"))).forEach((key, value) -> properties.add(key + "=" + value));
        return name + properties;
    }

    private static void volume(long x, long y, long z) throws IOException {
        if (x <= 0 || y <= 0 || z <= 0 || x > Schematic.MAX_VOLUME || y > Schematic.MAX_VOLUME
                || z > Schematic.MAX_VOLUME || x * y > Schematic.MAX_VOLUME || x * y * z > Schematic.MAX_VOLUME) {
            throw new IOException("Blueprint volume is too large or empty");
        }
    }

    static int bits(int paletteSize) {
        return Math.max(2, 32 - Integer.numberOfLeadingZeros(paletteSize - 1));
    }

    private static int packed(long[] data, int bits, long index) {
        long start = index * bits;
        int word = (int) (start >>> 6);
        int offset = (int) (start & 63);
        long value = data[word] >>> offset;
        if (offset + bits > 64) {
            value |= data[word + 1] << 64 - offset;
        }
        return (int) (value & (1L << bits) - 1);
    }

    private static Schematic litematic(Map<String, Object> root) throws IOException {
        List<Schematic.Voxel> voxels = new ArrayList<>();
        List<Display> displays = new ArrayList<>();
        for (Object value : map(root.get("Regions")).values()) {
            Map<String, Object> region = map(value);
            Map<String, Object> size = map(region.get("Size"));
            Map<String, Object> position = map(region.get("Position"));
            int[] low = new int[3];
            int[] length = new int[3];
            String[] axes = {"x", "y", "z"};
            for (int axis = 0; axis < 3; axis++) {
                int signed = number(size.get(axes[axis]));
                length[axis] = Math.abs(signed);
                low[axis] = number(position.get(axes[axis])) + (signed < 0 ? signed + 1 : 0);
            }
            volume(length[0], length[1], length[2]);
            if (region.get("Entities") != null) {
                for (Object value2 : list(region.get("Entities"))) {
                    Map<String, Object> entity = map(value2);
                    display(displays, entity, entity.get("Pos"), number(position.get("x")),
                            number(position.get("y")), number(position.get("z")));
                }
            }
            List<?> palette = list(region.get("BlockStatePalette"));
            long[] data = (long[]) region.get("BlockStates");
            int bits = bits(palette.size());
            Map<List<Integer>, Object> entities = new HashMap<>();
            if (region.get("TileEntities") != null) {
                for (Object entry : list(region.get("TileEntities"))) {
                    Map<String, Object> entity = map(entry);
                    entities.put(List.of(number(entity.get("x")), number(entity.get("y")), number(entity.get("z"))),
                            entity);
                }
            }
            for (int y = 0; y < length[1]; y++) {
                for (int z = 0; z < length[2]; z++) {
                    for (int x = 0; x < length[0]; x++) {
                        long index = ((long) y * length[2] + z) * length[0] + x;
                        String state = state(palette.get(packed(data, bits, index)));
                        add(voxels, low[0] + x, low[1] + y, low[2] + z, state, entities.get(List.of(x, y, z)));
                    }
                }
            }
        }
        Object author = root.get("Metadata") == null ? null : map(root.get("Metadata")).get("Author");
        return normalized(author == null ? "" : author.toString(), voxels, displays);
    }

    private static Schematic sponge(Map<String, Object> root) throws IOException {
        Map<String, Object> schematic = root.containsKey("Schematic") ? map(root.get("Schematic")) : root;
        Map<String, Object> blocks = schematic.containsKey("Blocks") ? map(schematic.get("Blocks")) : schematic;
        int width = number(schematic.get("Width")) & 0xffff;
        int height = number(schematic.get("Height")) & 0xffff;
        int length = number(schematic.get("Length")) & 0xffff;
        volume(width, height, length);
        Map<Integer, String> palette = new LinkedHashMap<>();
        map(blocks.get("Palette")).forEach((state, index) -> palette.put(number(index), state));
        byte[] data = (byte[]) (blocks.containsKey("Data") ? blocks.get("Data") : blocks.get("BlockData"));
        List<Schematic.Voxel> voxels = new ArrayList<>();
        int cursor = 0;
        Map<List<Integer>, Object> entities = new HashMap<>();
        Object listed = blocks.containsKey("BlockEntities") ? blocks.get("BlockEntities")
                : blocks.get("TileEntities");
        if (listed != null) {
            for (Object entry : list(listed)) {
                Map<String, Object> entity = map(entry);
                int[] position = (int[]) entity.get("Pos");
                entities.put(List.of(position[0], position[1], position[2]),
                        entity.containsKey("Data") ? entity.get("Data") : entity);
            }
        }
        for (int index = 0; index < width * height * length; index++) {
            int value = 0;
            int shift = 0;
            byte next;
            do {
                next = data[cursor++];
                value |= (next & 0x7f) << shift;
                shift += 7;
            } while ((next & 0x80) != 0 && shift < 35);
            int x = index % width;
            int y = index / (width * length);
            int z = index / width % length;
            add(voxels, x, y, z, palette.get(value), entities.get(List.of(x, y, z)));
        }
        Object author = schematic.get("Metadata") == null ? null : map(schematic.get("Metadata")).get("Author");
        return normalized(author == null ? "" : author.toString(), voxels);
    }

    private static Schematic structure(Map<String, Object> root) throws IOException {
        List<?> palette = root.containsKey("palettes") ? list(list(root.get("palettes")).getFirst())
                : list(root.get("palette"));
        List<Schematic.Voxel> voxels = new ArrayList<>();
        for (Object value : list(root.get("blocks"))) {
            Map<String, Object> block = map(value);
            List<?> position = list(block.get("pos"));
            add(voxels, number(position.get(0)), number(position.get(1)), number(position.get(2)),
                    state(palette.get(number(block.get("state")))), block.get("nbt"));
        }
        List<Display> displays = new ArrayList<>();
        if (root.get("entities") != null) {
            for (Object value : list(root.get("entities"))) {
                Map<String, Object> entity = map(value);
                display(displays, map(entity.get("nbt")), entity.get("pos"), 0, 0, 0);
            }
        }
        return normalized(root.get("author") == null ? "" : root.get("author").toString(), voxels, displays);
    }

    private static Schematic classic(Map<String, Object> root, IntFunction<String> legacy) throws IOException {
        int width = number(root.get("Width")) & 0xffff;
        int height = number(root.get("Height")) & 0xffff;
        int length = number(root.get("Length")) & 0xffff;
        volume(width, height, length);
        byte[] blocks = (byte[]) root.get("Blocks");
        byte[] data = (byte[]) root.get("Data");
        Map<List<Integer>, Object> entities = new HashMap<>();
        if (root.get("TileEntities") != null) {
            for (Object entry : list(root.get("TileEntities"))) {
                Map<String, Object> entity = map(entry);
                entities.put(List.of(number(entity.get("x")), number(entity.get("y")), number(entity.get("z"))),
                        entity);
            }
        }
        List<Schematic.Voxel> voxels = new ArrayList<>();
        for (int index = 0; index < width * height * length; index++) {
            int id = blocks[index] & 0xff;
            if (id == 0) {
                continue;
            }
            int x = index % width;
            int y = index / (width * length);
            int z = index / width % length;
            add(voxels, x, y, z, legacy.apply(id << 4 | data[index] & 0xf), entities.get(List.of(x, y, z)));
        }
        return normalized("", voxels);
    }

    private static Schematic bedrock(Map<String, Object> root) throws IOException {
        List<?> size = list(root.get("size"));
        int width = number(size.get(0));
        int height = number(size.get(1));
        int length = number(size.get(2));
        volume(width, height, length);
        Map<String, Object> structure = map(root.get("structure"));
        List<?> indices = list(list(structure.get("block_indices")).getFirst());
        List<?> palette = list(map(map(structure.get("palette")).get("default")).get("block_palette"));
        List<Schematic.Voxel> voxels = new ArrayList<>();
        for (int index = 0; index < width * height * length; index++) {
            int chosen = number(indices.get(index));
            if (chosen < 0) {
                continue;
            }
            Map<String, Object> block = map(palette.get(chosen));
            add(voxels, index / (height * length), index / length % height, index % length,
                    Bedrock.state((String) block.get("name"), map(block.get("states"))), null);
        }
        return normalized("", voxels);
    }

    private static void add(List<Schematic.Voxel> voxels, int x, int y, int z, String state, Object entity)
            throws IOException {
        if (state == null) {
            throw new IOException("Damaged palette");
        }
        if (!Schematic.air(state)) {
            if (voxels.size() >= Schematic.MAX_BLOCKS) {
                throw new IOException("More than " + Schematic.MAX_BLOCKS + " blocks");
            }
            voxels.add(new Schematic.Voxel(x, y, z, state, Decoration.read(state, entity)));
        }
    }

    private static void display(List<Display> displays, Map<String, Object> entity, Object position, int x, int y,
                                int z) {
        if (!(entity.get("id") instanceof String kind) || !Display.KINDS.contains(kind)
                || !(position instanceof List<?> point) || point.size() != 3
                || displays.size() >= MAX_DISPLAYS) {
            return;
        }
        int facing = entity.get("Facing") instanceof Number number ? Math.floorMod(number.intValue(), 6) : 2;
        float yaw = entity.get("Rotation") instanceof List<?> rotation && !rotation.isEmpty()
                ? ((Number) rotation.getFirst()).floatValue() : 0;
        List<String> items = new ArrayList<>();
        if (kind.equals(Display.STAND)) {
            Map<?, ?> equipment = entity.get("equipment") instanceof Map<?, ?> found ? found : Map.of();
            Display.SLOTS.forEach(slot -> items.add(item(equipment.get(slot))));
        } else {
            items.add(item(entity.get("Item")));
        }
        displays.add(new Display(x + (int) Math.floor(((Number) point.get(0)).doubleValue()),
                y + (int) Math.floor(((Number) point.get(1)).doubleValue()),
                z + (int) Math.floor(((Number) point.get(2)).doubleValue()), kind, Display.FACINGS.get(facing), yaw,
                items));
    }

    private static String item(Object stack) {
        return stack instanceof Map<?, ?> values && values.get("id") instanceof String id ? id : "";
    }

    private static Map<String, Object> entity(Display display) {
        Map<String, Object> entity = new LinkedHashMap<>();
        entity.put("id", display.kind());
        entity.put("Pos", List.of(display.x() + 0.5, display.y() + (display.stand() ? 0.0 : 0.5),
                display.z() + 0.5));
        entity.put("Rotation", List.of(display.yaw(), 0.0F));
        if (display.stand()) {
            Map<String, Object> equipment = new LinkedHashMap<>();
            for (int slot = 0; slot < display.items().size(); slot++) {
                if (!display.items().get(slot).isEmpty()) {
                    equipment.put(Display.SLOTS.get(slot), stack(display.items().get(slot)));
                }
            }
            entity.put("equipment", equipment);
        } else {
            entity.put("Facing", (byte) Display.FACINGS.indexOf(display.facing()));
            if (!display.items().getFirst().isEmpty()) {
                entity.put("Item", stack(display.items().getFirst()));
            }
        }
        return entity;
    }

    private static Map<String, Object> stack(String id) {
        Map<String, Object> stack = new LinkedHashMap<>();
        stack.put("id", id);
        stack.put("count", 1);
        return stack;
    }

    public static Schematic normalized(String author, List<Schematic.Voxel> voxels) throws IOException {
        return normalized(author, voxels, List.of());
    }

    public static Schematic normalized(String author, List<Schematic.Voxel> voxels, List<Display> displays)
            throws IOException {
        if (voxels.isEmpty()) {
            throw new IOException("The blueprint has no blocks");
        }
        int[] low = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] high = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        List<int[]> points = new ArrayList<>();
        voxels.forEach(voxel -> points.add(new int[]{voxel.x(), voxel.y(), voxel.z()}));
        displays.forEach(display -> points.add(new int[]{display.x(), display.y(), display.z()}));
        for (int[] point : points) {
            for (int axis = 0; axis < 3; axis++) {
                low[axis] = Math.min(low[axis], point[axis]);
                high[axis] = Math.max(high[axis], point[axis]);
            }
        }
        List<Schematic.Voxel> moved = voxels.stream()
                .map(voxel -> voxel.at(voxel.x() - low[0], voxel.y() - low[1], voxel.z() - low[2]))
                .toList();
        return new Schematic(author, high[0] - low[0] + 1, high[1] - low[1] + 1, high[2] - low[2] + 1, moved,
                displays.stream().map(display -> display.at(display.x() - low[0], display.y() - low[1],
                        display.z() - low[2])).toList());
    }

    public static void writeLitematic(OutputStream target, Schematic schematic, String name, int dataVersion,
                                      long time) throws IOException {
        Map<String, Integer> indices = new LinkedHashMap<>();
        indices.put("minecraft:air", 0);
        schematic.voxels().forEach(voxel -> indices.putIfAbsent(voxel.state(), indices.size()));
        int bits = bits(indices.size());
        long volume = (long) schematic.sizeX() * schematic.sizeY() * schematic.sizeZ();
        long[] data = new long[(int) ((volume * bits + 63) / 64)];
        for (Schematic.Voxel voxel : schematic.voxels()) {
            long index = ((long) voxel.y() * schematic.sizeZ() + voxel.z()) * schematic.sizeX() + voxel.x();
            long start = index * bits;
            int word = (int) (start >>> 6);
            int offset = (int) (start & 63);
            long value = indices.get(voxel.state());
            data[word] |= value << offset;
            if (offset + bits > 64) {
                data[word + 1] |= value >>> 64 - offset;
            }
        }
        Map<String, Object> region = new LinkedHashMap<>();
        region.put("Position", vector(0, 0, 0));
        region.put("Size", vector(schematic.sizeX(), schematic.sizeY(), schematic.sizeZ()));
        region.put("BlockStatePalette", indices.keySet().stream().map(SchematicFiles::entry).toList());
        region.put("BlockStates", data);
        region.put("TileEntities", schematic.voxels().stream()
                .filter(voxel -> !voxel.decoration().equals(Decoration.NONE))
                .map(voxel -> voxel.decoration().write(voxel.state(), voxel.x(), voxel.y(), voxel.z()))
                .toList());
        region.put("Entities", schematic.displays().stream().map(SchematicFiles::entity).toList());
        for (String empty : List.of("PendingBlockTicks", "PendingFluidTicks")) {
            region.put(empty, List.of());
        }
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("Name", name);
        metadata.put("Author", schematic.author());
        metadata.put("Description", "");
        metadata.put("RegionCount", 1);
        metadata.put("TotalBlocks", schematic.voxels().size());
        metadata.put("TotalVolume", (int) volume);
        metadata.put("EnclosingSize", vector(schematic.sizeX(), schematic.sizeY(), schematic.sizeZ()));
        metadata.put("TimeCreated", time);
        metadata.put("TimeModified", time);
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("MinecraftDataVersion", dataVersion);
        root.put("Version", LITEMATIC_VERSION);
        root.put("Metadata", metadata);
        root.put("Regions", Map.of(name, region));
        Nbt.write(target, root);
    }

    private static Map<String, Object> vector(int x, int y, int z) {
        Map<String, Object> vector = new LinkedHashMap<>();
        vector.put("x", x);
        vector.put("y", y);
        vector.put("z", z);
        return vector;
    }

    private static Map<String, Object> entry(String state) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("Name", Schematic.block(state));
        int bracket = state.indexOf('[');
        if (bracket >= 0) {
            Map<String, Object> properties = new LinkedHashMap<>();
            for (String pair : state.substring(bracket + 1, state.length() - 1).split(",")) {
                String[] parts = pair.split("=", 2);
                properties.put(parts[0], parts[1]);
            }
            entry.put("Properties", properties);
        }
        return entry;
    }
}
