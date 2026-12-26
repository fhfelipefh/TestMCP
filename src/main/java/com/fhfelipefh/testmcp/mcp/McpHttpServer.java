package com.fhfelipefh.testmcp.mcp;

import com.fhfelipefh.testmcp.security.AccessToken;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class McpHttpServer implements AutoCloseable {

    public static final String PATH = "/mcp";
    private static final String COMPANION_PATH = PATH + "/companion";
    private static final int MAX_BODY = 1 << 20;

    private final HttpServer server;
    private final ExecutorService executor;
    private final McpProtocol protocol;
    private final AccessToken token;

    public McpHttpServer(int port, McpProtocol protocol, AccessToken token) throws IOException {
        this.protocol = protocol;
        this.token = token;
        InetAddress loopback = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
        server = HttpServer.create(new InetSocketAddress(loopback, port), 0);
        executor = Executors.newFixedThreadPool(4, runnable -> {
            Thread thread = new Thread(runnable, "testmcp-http");
            thread.setDaemon(true);
            return thread;
        });
        server.setExecutor(executor);
        server.createContext(PATH, this::handle);
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public String url() {
        return "http://127.0.0.1:" + port() + PATH;
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!localOrigin(exchange.getRequestHeaders().getFirst("Origin"))
                    || !localHost(exchange.getRequestHeaders().getFirst("Host"))) {
                exchange.sendResponseHeaders(403, -1);
                return;
            }
            if (!token.matches(exchange.getRequestHeaders().getFirst("Authorization"))) {
                exchange.sendResponseHeaders(401, -1);
                return;
            }
            if (!exchange.getRequestMethod().equals("POST")) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            byte[] body;
            try (InputStream input = exchange.getRequestBody()) {
                body = input.readNBytes(MAX_BODY + 1);
            }
            if (body.length > MAX_BODY) {
                exchange.sendResponseHeaders(413, -1);
                return;
            }
            Optional<String> response = protocol.handle(new String(body, StandardCharsets.UTF_8),
                    exchange.getRequestURI().getPath().equals(COMPANION_PATH));
            if (response.isEmpty()) {
                exchange.sendResponseHeaders(202, -1);
                return;
            }
            byte[] payload = response.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, payload.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(payload);
            }
        }
    }

    private static boolean localOrigin(String origin) {
        if (origin == null) {
            return true;
        }
        try {
            return localName(URI.create(origin).getHost());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private boolean localHost(String host) {
        return host != null && (host.equals("127.0.0.1:" + port()) || host.equals("localhost:" + port()));
    }

    private static boolean localName(String name) {
        return "127.0.0.1".equals(name) || "localhost".equals(name);
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
