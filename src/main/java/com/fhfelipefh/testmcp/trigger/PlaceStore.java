package com.fhfelipefh.testmcp.trigger;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public class PlaceStore {

    public record Place(int x, int y, int z) {
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;

    public PlaceStore(Path file) {
        this.file = file;
    }

    public synchronized Map<String, Place> forWorld(String world) {
        return all().getOrDefault(world, Map.of());
    }

    public synchronized void put(String world, String name, Place place) {
        String key = Phrases.normalize(name);
        if (key.isEmpty()) {
            throw new IllegalArgumentException("A place needs a name");
        }
        Map<String, Map<String, Place>> updated = all();
        updated.computeIfAbsent(world, ignored -> new LinkedHashMap<>()).put(key, place);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(updated));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private Map<String, Map<String, Place>> all() {
        if (!Files.exists(file)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Map<String, Place>> loaded = GSON.fromJson(Files.readString(file),
                    new TypeToken<LinkedHashMap<String, LinkedHashMap<String, Place>>>() {
                    }.getType());
            return loaded == null ? new LinkedHashMap<>() : loaded;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
