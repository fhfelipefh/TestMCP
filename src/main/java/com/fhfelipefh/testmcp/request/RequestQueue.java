package com.fhfelipefh.testmcp.request;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public class RequestQueue {

    private static final int LIMIT = 20;
    private static final int MAX_TEXT = 500;

    private final Deque<String> pending = new ArrayDeque<>();
    private CompletableFuture<String> waiter;

    public synchronized boolean offer(String text) {
        String kept = text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text;
        if (waiter != null && waiter.complete(kept)) {
            waiter = null;
            return true;
        }
        if (pending.size() == LIMIT) {
            pending.removeFirst();
        }
        pending.addLast(kept);
        return false;
    }

    public synchronized CompletableFuture<String> take(long waitMillis) {
        if (!pending.isEmpty()) {
            return CompletableFuture.completedFuture(pending.removeFirst());
        }
        if (waiter != null) {
            waiter.complete("");
        }
        waiter = new CompletableFuture<String>().completeOnTimeout("", waitMillis, TimeUnit.MILLISECONDS);
        return waiter;
    }
}
