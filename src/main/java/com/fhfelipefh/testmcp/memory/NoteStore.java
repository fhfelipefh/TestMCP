package com.fhfelipefh.testmcp.memory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public class NoteStore {

    public static final int MAX_TEXT = 500;

    public record Note(String id, String world, String dimension, String text, String position, String createdAt,
                       String author) {

        public int[] coordinates() {
            return Arrays.stream(position.split(",")).mapToInt(part -> Integer.parseInt(part.trim())).toArray();
        }

        public boolean in(String currentDimension) {
            return dimension == null || dimension.equals(currentDimension);
        }

        private Note identified() {
            if (id != null) {
                return this;
            }
            String derived = shortId(UUID.nameUUIDFromBytes((world + createdAt).getBytes(StandardCharsets.UTF_8)));
            return new Note(derived, world, dimension, text, position, createdAt, author);
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private List<Note> cache;

    public NoteStore(Path file) {
        this.file = file;
    }

    public synchronized Note add(String world, String dimension, String text, String position, String author) {
        String kept = text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text;
        Note note = new Note(shortId(UUID.randomUUID()), world, dimension, kept, position,
                Instant.now().toString(), author);
        List<Note> notes = new ArrayList<>(all());
        notes.add(note);
        save(notes);
        return note;
    }

    public synchronized boolean remove(String world, String id) {
        List<Note> notes = new ArrayList<>(all());
        boolean removed = notes.removeIf(note -> note.world().equals(world) && note.id().equals(id));
        if (removed) {
            save(notes);
        }
        return removed;
    }

    public synchronized List<Note> forWorld(String world) {
        return all().stream().filter(note -> note.world().equals(world)).toList();
    }

    private static String shortId(UUID uuid) {
        return uuid.toString().substring(0, 8);
    }

    private void save(List<Note> notes) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(notes));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        cache = List.copyOf(notes);
    }

    private List<Note> all() {
        if (cache == null) {
            cache = load();
        }
        return cache;
    }

    private List<Note> load() {
        if (!Files.exists(file)) {
            return List.of();
        }
        try {
            Note[] notes = GSON.fromJson(Files.readString(file), Note[].class);
            return notes == null ? List.of() : Arrays.stream(notes).map(Note::identified).toList();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
