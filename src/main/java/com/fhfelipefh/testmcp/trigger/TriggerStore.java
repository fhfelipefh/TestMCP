package com.fhfelipefh.testmcp.trigger;

import java.util.Comparator;
import java.util.Optional;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TriggerStore {

    public static final int MAX_PER_WORLD = 32;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private Map<String, List<Trigger>> cache;

    public TriggerStore(Path file) {
        this.file = file;
    }

    public synchronized List<Trigger> forWorld(String world) {
        return all().getOrDefault(world, List.of());
    }

    public record Match(Trigger trigger, Phrases.Slots slots, boolean exact, String phrase) {
    }

    private static final double LIKELY = 0.5;

    public synchronized Optional<Match> command(String world, String said) {
        List<Trigger> commands = forWorld(world).stream().filter(Trigger::command)
                .sorted(Comparator.comparing((Trigger trigger) -> trigger.when().phrases().stream()
                        .anyMatch(Phrases::open))).toList();
        for (Trigger trigger : commands) {
            Optional<Phrases.Slots> slots = Phrases.match(trigger.when().phrases(), said);
            if (slots.isPresent()) {
                return Optional.of(new Match(trigger, slots.get(), true, said));
            }
        }
        Match best = null;
        double bestScore = 0;
        for (Trigger trigger : commands) {
            for (String phrase : trigger.when().phrases().stream().filter(p -> !Phrases.open(p)).toList()) {
                double score = Phrases.similarity(phrase, said);
                if (score >= LIKELY && score > bestScore) {
                    bestScore = score;
                    best = new Match(trigger, new Phrases.Slots(Phrases.number(said).orElse(0), "", ""), score >= 1,
                            phrase);
                }
            }
        }
        return Optional.ofNullable(best);
    }

    public synchronized void put(String world, Trigger trigger) {
        List<Trigger> triggers = new ArrayList<>(forWorld(world));
        triggers.removeIf(existing -> existing.name().equals(trigger.name()));
        if (triggers.size() >= MAX_PER_WORLD) {
            throw new IllegalStateException("Limit of " + MAX_PER_WORLD + " triggers reached");
        }
        triggers.add(trigger);
        save(world, triggers);
    }

    public synchronized boolean remove(String world, String name) {
        List<Trigger> triggers = new ArrayList<>(forWorld(world));
        boolean removed = triggers.removeIf(trigger -> trigger.name().equals(name));
        if (removed) {
            save(world, triggers);
        }
        return removed;
    }

    private void save(String world, List<Trigger> triggers) {
        Map<String, List<Trigger>> updated = new LinkedHashMap<>(all());
        updated.put(world, List.copyOf(triggers));
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(updated));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        cache = updated;
    }

    private Map<String, List<Trigger>> all() {
        if (cache == null) {
            cache = load();
        }
        return cache;
    }

    private Map<String, List<Trigger>> load() {
        if (!Files.exists(file)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, List<Trigger>> loaded = GSON.fromJson(Files.readString(file),
                    new TypeToken<LinkedHashMap<String, List<Trigger>>>() {
                    }.getType());
            return loaded == null ? new LinkedHashMap<>() : loaded;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
