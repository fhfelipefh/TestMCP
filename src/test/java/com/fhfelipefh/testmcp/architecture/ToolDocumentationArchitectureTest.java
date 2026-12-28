package com.fhfelipefh.testmcp.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolDocumentationArchitectureTest {

    @Test
    void everyToolMustBeDeclaredOnPublicPages() throws IOException {
        List<String> tools = Sources.tools();
        assertTrue(tools.size() > 60, "Tool registrations not found: " + tools);
        for (String page : List.of("README.md", "CURSEFORGE_PROJECT.md")) {
            String content = Files.readString(Path.of(page));
            tools.forEach(tool -> assertTrue(content.contains("`" + tool + "`"), page + " must declare " + tool));
        }
    }
}
