package com.fhfelipefh.testmcp.architecture;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CurseForgeSafetyArchitectureTest {

    @Test
    void noRuntimeCodeExecutionOrDownloads() {
        List<String> forbidden = List.of("ProcessBuilder", "Runtime.getRuntime", "URLClassLoader", "ScriptEngine",
                "defineClass", "java.net.http", "openStream()", "java.net.Socket");
        List<String> violations = Sources.production().stream()
                .flatMap(path -> forbidden.stream().filter(Sources.read(path)::contains)
                        .map(token -> path + " uses " + token))
                .toList();
        assertTrue(violations.isEmpty(), String.join(System.lineSeparator(), violations));
    }

    @Test
    void serverMustBindOnlyToLoopback() {
        for (Path path : Sources.production()) {
            String content = Sources.read(path);
            assertTrue(!content.contains("0.0.0.0") && !content.contains("InetSocketAddress(port"),
                    path + " must not listen on the network");
        }
        String server = Sources.read(Path.of("src/main/java/com/fhfelipefh/testmcp/mcp/McpHttpServer.java"));
        assertTrue(server.contains("new byte[]{127, 0, 0, 1}"));
        assertTrue(server.contains("token.matches("));
    }

    @Test
    void onlyTheLoopbackProbeOpensConnections() {
        List<String> users = Sources.production().stream()
                .filter(path -> Sources.read(path).contains("openConnection"))
                .map(path -> path.getFileName().toString()).toList();
        assertEquals(List.of("ConnectionProbe.java"), users);
    }

    @Test
    void agentMustNeverGrantConsentOrResume() {
        for (Path path : Sources.production()) {
            if (path.toString().contains("tool") || path.toString().contains("testing")) {
                String content = Sources.read(path);
                assertTrue(!content.contains("setConsent") && !content.contains("setPaused")
                        && !content.contains("setReadOnly") && !content.contains("togglePause"),
                        path + " must not change player controls");
            }
        }
    }
}
