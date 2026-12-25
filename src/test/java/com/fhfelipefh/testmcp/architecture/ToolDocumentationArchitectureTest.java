package com.fhfelipefh.testmcp.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolDocumentationArchitectureTest {

    private static final Pattern REGISTRATION = Pattern.compile("Tools\\.(add|inWorld)\\(runtime, \"([a-z_]+)\"");

    @Test
    void everyToolMustBeDeclaredOnPublicPages() throws IOException {
        List<String> tools = new ArrayList<>();
        for (Path path : Sources.production()) {
            Matcher matcher = REGISTRATION.matcher(Sources.read(path));
            while (matcher.find()) {
                tools.add(matcher.group(2));
            }
        }
        assertTrue(tools.size() > 30, "Tool registrations not found: " + tools);
        for (String page : List.of("README.md", "CURSEFORGE_PROJECT.md")) {
            String content = Files.readString(Path.of(page));
            tools.forEach(tool -> assertTrue(content.contains("`" + tool + "`"), page + " must declare " + tool));
        }
    }
}
