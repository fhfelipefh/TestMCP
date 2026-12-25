package com.fhfelipefh.testmcp.event;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;

public class EventLog {

    public record Event(long sequence, String type, String detail) {
    }

    private static final int CAPACITY = 500;
    private static final Set<String> PRIVATE_TYPES = Set.of("chat", "game");

    private final Deque<Event> events = new ArrayDeque<>();
    private long sequence;

    public synchronized void add(String type, String detail) {
        events.addLast(new Event(++sequence, type, detail));
        if (events.size() > CAPACITY) {
            events.removeFirst();
        }
    }

    public synchronized long lastSequence() {
        return sequence;
    }

    public synchronized boolean contains(String type, String text, long after) {
        return events.stream().anyMatch(event -> event.sequence() > after
                && event.type().equals(type) && event.detail().contains(text));
    }

    public synchronized JsonArray commandOutput(long after, boolean includeChat) {
        JsonArray array = new JsonArray();
        events.stream().filter(event -> event.sequence() > after)
                .filter(event -> event.type().equals("game") || event.type().equals("command_error")
                        || (includeChat && event.type().equals("chat")))
                .forEach(event -> array.add(event.detail()));
        return array;
    }

    public synchronized boolean any(String type, long after) {
        return events.stream().anyMatch(event -> event.sequence() > after && event.type().equals(type));
    }

    public synchronized JsonArray since(long after, boolean includeChat) {
        JsonArray array = new JsonArray();
        for (Event event : events) {
            if (event.sequence() <= after || (!includeChat && PRIVATE_TYPES.contains(event.type()))) {
                continue;
            }
            JsonObject json = new JsonObject();
            json.addProperty("sequence", event.sequence());
            json.addProperty("type", event.type());
            json.addProperty("detail", event.detail());
            array.add(json);
        }
        return array;
    }
}
