package com.fhfelipefh.testmcp.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestRecordArchitectureTest {

    private static final Path SCRIPTS = Path.of("scripts", "ingame");
    private static final Pattern SCRIPT_ROW = Pattern.compile("(?m)^\\| `([a-z_]+\\.py)` \\|");
    private static final Pattern TOOL_ROW =
            Pattern.compile("(?m)^\\| `([a-z0-9_]+)` \\| (Game|Unit|Not repeated) \\|");
    private static final Pattern PRIVATE = Pattern.compile("Users[/\\\\]|Bearer [A-Za-z0-9]{8}|https?://(?!127\\.0\\.0\\.1)");

    @Test
    void everyCompanionToolMustHaveItsCoverageRecorded() throws IOException {
        Set<String> recorded = TOOL_ROW.matcher(Files.readString(Path.of("TESTING.md"))).results()
                .map(match -> match.group(1)).collect(Collectors.toSet());
        List<String> missing = Sources.tools().stream().filter(tool -> tool.startsWith("ai_"))
                .filter(tool -> !recorded.contains(tool)).toList();
        assertEquals(List.of(), missing, "TESTING.md must state how these tools are covered");
        List<String> unknown = recorded.stream().filter(tool -> !Sources.tools().contains(tool)).toList();
        assertEquals(List.of(), unknown, "TESTING.md records tools that do not exist");
    }

    @Test
    void theRecordedScriptsMustExist() throws IOException {
        Set<String> listed = SCRIPT_ROW.matcher(Files.readString(Path.of("TESTING.md"))).results()
                .map(match -> match.group(1)).collect(Collectors.toSet());
        try (Stream<Path> files = Files.list(SCRIPTS)) {
            Set<String> present = files.map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(".py") && !name.equals("client.py")).collect(Collectors.toSet());
            assertEquals(present, listed, "TESTING.md and scripts/ingame must list the same scripts");
        }
    }

    @Test
    void testScriptsMustStayLocalAndCarryNoSecrets() throws IOException {
        try (Stream<Path> files = Files.list(SCRIPTS)) {
            for (Path path : files.filter(file -> file.toString().endsWith(".py")).toList()) {
                assertTrue(!PRIVATE.matcher(Files.readString(path)).find(), path + " must stay local and private");
            }
        }
    }

    @Test
    void commandBlocksMustRequireTheOwnersPermission() {
        String tools = Sources.read(Path.of("src", "client", "java", "com", "fhfelipefh", "testmcp", "client",
                "tool", "CompanionTools.java"));
        String writing = Sources.read(Path.of("src", "client", "java", "com", "fhfelipefh", "testmcp", "client",
                "companion", "Writing.java"));
        assertTrue(tools.contains("owner.canUseGameMasterBlocks()"));
        assertTrue(writing.contains("!allowed || !player.gameMode.isCreative()"));
    }
}
