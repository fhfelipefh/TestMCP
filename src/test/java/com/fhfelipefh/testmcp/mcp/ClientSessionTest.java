package com.fhfelipefh.testmcp.mcp;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientSessionTest {

    @Test
    void initializeRecordsACleanedClientNameAndPingDoesNot() {
        AtomicLong now = new AtomicLong();
        ClientSession session = new ClientSession(now::get);
        McpProtocol protocol = new McpProtocol(null, "test", 5, session);
        protocol.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}");
        assertTrue(session.current().isEmpty());
        protocol.handle("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"initialize\","
                + "\"params\":{\"clientInfo\":{\"name\":\"claude\u00a7c-code\"}}}");
        now.set(3000);
        ClientSession.Client client = session.current().orElseThrow();
        assertEquals("claudec-code", client.name());
        assertEquals(3, client.secondsIdle());
    }
}
