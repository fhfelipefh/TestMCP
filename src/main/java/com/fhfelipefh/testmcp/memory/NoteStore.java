package com.fhfelipefh.testmcp.memory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class NoteStore {

    public record Note(String world, String text, String position, String createdAt, String author) {
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;

    public NoteStore(Path file) {
        this.file = file;
    }

    public synchronized Note add(String world, String text, String position) {
        List<Note> notes = new ArrayList<>(all());
        Note note = new Note(world, text, position, Instant.now().toString(), "TestMCP");
        notes.add(note);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(notes));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return note;
    }

    public synchronized List<Note> forWorld(String world) {
        return all().stream().filter(note -> note.world().equals(world)).toList();
    }

    private List<Note> all() {
        if (!Files.exists(file)) {
            return List.of();
        }
        try {
            Note[] notes = GSON.fromJson(Files.readString(file), Note[].class);
            return notes == null ? List.of() : List.of(notes);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
