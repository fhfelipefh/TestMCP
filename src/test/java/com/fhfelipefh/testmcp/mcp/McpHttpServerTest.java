package com.fhfelipefh.testmcp.mcp;

import com.fhfelipefh.testmcp.security.AccessToken;
import com.fhfelipefh.testmcp.security.ConnectionProbe;
import com.fhfelipefh.testmcp.security.Consent;
import com.fhfelipefh.testmcp.security.ControlState;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpHttpServerTest {

    private static McpProtocol protocol() {
        ToolRegistry registry = new ToolRegistry(new ControlState(() -> 0L));
        registry.register(new ToolSpec("echo", "echo", ToolSpec.schema("text!:string"), false, Consent.NONE,
                arguments -> CompletableFuture.completedFuture(ToolResult.ok(arguments.get("text").getAsString()))));
        return new McpProtocol(registry, "test", 5, new ClientSession(System::currentTimeMillis));
    }

    @Test
    void rejectsMissingWrongTokenAndForeignOrigin() throws IOException, InterruptedException {
        AccessToken token = AccessToken.generate();
        try (McpHttpServer server = new McpHttpServer(0, protocol(), token);
             HttpClient client = HttpClient.newHttpClient()) {
            assertEquals(200, ConnectionProbe.status(server.port(), token));
            assertEquals(401, ConnectionProbe.status(server.port(), AccessToken.generate()));
            HttpRequest foreign = HttpRequest.newBuilder(URI.create(server.url()))
                    .header("Authorization", "Bearer " + token.value())
                    .header("Origin", "http://evil.example")
                    .POST(HttpRequest.BodyPublishers.ofString("{}")).build();
            assertEquals(403, client.send(foreign, HttpResponse.BodyHandlers.discarding()).statusCode());
        }
    }

    @Test
    void speaksInitializeListAndCall() {
        McpProtocol protocol = protocol();
        assertTrue(protocol.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}")
                .orElseThrow().contains("\"name\":\"testmcp\""));
        assertTrue(protocol.handle("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}")
                .orElseThrow().contains("\"echo\""));
        assertTrue(protocol.handle("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"echo\",\"arguments\":{\"text\":\"oi\"}}}").orElseThrow().contains("\"oi\""));
        assertTrue(protocol.handle("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}").isEmpty());
        assertTrue(protocol.handle("nope").orElseThrow().contains("-32700"));
    }
}
