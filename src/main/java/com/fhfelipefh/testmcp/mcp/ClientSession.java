package com.fhfelipefh.testmcp.mcp;

import java.util.Optional;
import java.util.function.LongSupplier;

public class ClientSession {

    private static final int MAX_NAME = 40;

    public record Client(String name, long connection, long secondsIdle) {
    }

    private final LongSupplier clock;
    private String name;
    private long connections;
    private long lastRequest;

    public ClientSession(LongSupplier clock) {
        this.clock = clock;
    }

    public synchronized void connected(String reported) {
        String clean = reported.replaceAll("[^\\p{L}\\p{N} ._/-]", "").strip();
        name = clean.isEmpty() ? "MCP" : clean.substring(0, Math.min(clean.length(), MAX_NAME));
        connections++;
        lastRequest = clock.getAsLong();
    }

    public synchronized void touched() {
        lastRequest = clock.getAsLong();
    }

    public synchronized Optional<Client> current() {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.of(new Client(name, connections, (clock.getAsLong() - lastRequest) / 1000));
    }

    private long characters;
    private long calls;

    public synchronized void spent(int length) {
        characters += length;
        calls++;
    }

    public synchronized long tokens() {
        return characters / 4;
    }

    public synchronized long calls() {
        return calls;
    }
}
