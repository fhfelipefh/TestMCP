package com.fhfelipefh.testmcp.request;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestQueueTest {

    @Test
    void aWaitingAgentReceivesTheRequestImmediately() {
        RequestQueue queue = new RequestQueue();
        var waiting = queue.take(5000);
        assertTrue(queue.offer("build a house"));
        assertEquals("build a house", waiting.join());
    }

    @Test
    void requestsSentWithoutAListenerAreKept() {
        RequestQueue queue = new RequestQueue();
        assertEquals("", queue.take(1).join());
        assertFalse(queue.offer("follow me"));
        assertEquals("follow me", queue.take(1).join());
    }
}
