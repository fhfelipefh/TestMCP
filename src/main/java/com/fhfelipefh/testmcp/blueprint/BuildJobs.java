package com.fhfelipefh.testmcp.blueprint;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class BuildJobs {

    public static final String LAST = "#";

    private static final Gson GSON = new Gson();

    public record Job(String name, int x, int y, int z, int quarters) {
    }

    private final Path file;

    public BuildJobs(Path file) {
        this.file = file;
    }

    private Map<String, Job> load() {
        try {
            if (Files.exists(file)) {
                Map<String, Job> jobs = GSON.fromJson(Files.readString(file),
                        new TypeToken<Map<String, Job>>() { }.getType());
                return jobs == null ? new HashMap<>() : jobs;
            }
            return new HashMap<>();
        } catch (IOException | JsonParseException exception) {
            return new HashMap<>();
        }
    }

    private void save(Map<String, Job> jobs) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(jobs));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public synchronized Optional<Job> get(String world) {
        return Optional.ofNullable(load().get(world));
    }

    public synchronized void put(String world, Job job) {
        Map<String, Job> jobs = load();
        jobs.put(world, job);
        save(jobs);
    }

    public synchronized void remove(String world) {
        Map<String, Job> jobs = load();
        if (jobs.remove(world) != null) {
            save(jobs);
        }
    }
}
