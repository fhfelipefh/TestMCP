package com.fhfelipefh.testmcp.memory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoteStoreTest {

    @TempDir
    Path directory;

    @Test
    void notesSurviveANewSessionAndCanBeForgotten() {
        Path file = directory.resolve("notes.json");
        NoteStore.Note note = new NoteStore(file).add("home", "minecraft:overworld", "base", "1, -60, 3", "agent");
        NoteStore reopened = new NoteStore(file);
        assertArrayEquals(new int[]{1, -60, 3}, reopened.forWorld("home").getFirst().coordinates());
        assertFalse(reopened.remove("other", note.id()));
        assertTrue(reopened.remove("home", note.id()));
        assertTrue(new NoteStore(file).forWorld("home").isEmpty());
    }

    @Test
    void notesFromTheFirstVersionGetAStableId() throws IOException {
        Path file = directory.resolve("notes.json");
        Files.writeString(file, "[{\"world\":\"home\",\"text\":\"old\",\"position\":\"0, 0, 0\","
                + "\"createdAt\":\"2026-12-25T00:00:00Z\",\"author\":\"TestMCP\"}]");
        String id = new NoteStore(file).forWorld("home").getFirst().id();
        assertEquals(id, new NoteStore(file).forWorld("home").getFirst().id());
    }
}
