package com.fhfelipefh.testmcp.trigger;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public class ChestMemory {

    private static final Gson GSON = new Gson();

    private final Path file;
    private Map<String, Map<String, Map<String, Integer>>> cache;

    public ChestMemory(Path file) {
        this.file = file;
    }

    public synchronized void remember(String world, String position, Map<String, Integer> items) {
        Map<String, Map<String, Integer>> chests = all().computeIfAbsent(world, ignored -> new LinkedHashMap<>());
        Map<String, Integer> previous = items.isEmpty() ? chests.remove(position) : chests.put(position, items);
        if (items.equals(previous) || items.isEmpty() && previous == null) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(cache));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public synchronized Map<String, Map<String, Integer>> forWorld(String world) {
        return Map.copyOf(all().getOrDefault(world, Map.of()));
    }

    private Map<String, Map<String, Map<String, Integer>>> all() {
        if (cache != null) {
            return cache;
        }
        cache = new LinkedHashMap<>();
        if (Files.exists(file)) {
            try {
                Map<String, Map<String, Map<String, Integer>>> loaded = GSON.fromJson(Files.readString(file),
                        new TypeToken<LinkedHashMap<String, LinkedHashMap<String, LinkedHashMap<String, Integer>>>>() {
                        }.getType());
                if (loaded != null) {
                    cache = loaded;
                }
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }
        return cache;
    }
}
