package com.fhfelipefh.testmcp.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CurseForgeAndRuntimeCompatibilityArchitectureTest {

    @Test
    void buildAndDescriptorsMustTargetMinecraft263AndJava25() throws IOException {
        assertContains("src/main/resources/fabric.mod.json", "\"minecraft\": \">=26.2 <=26.3\"");
        assertContains("src/main/resources/fabric.mod.json", "\"java\": \">=25\"");
        assertContains("build.gradle", "it.options.release = 25");
        assertContains("gradle.properties", "minecraft_target_version=26.3");
        assertContains("src/client/resources/testmcp.client.mixins.json", "\"compatibilityLevel\": \"JAVA_25\"");
    }

    @Test
    void publicPagesMustStateVersionAndSafety() throws IOException {
        for (String page : new String[]{"README.md", "CURSEFORGE_PROJECT.md"}) {
            assertContains(page, "Minecraft 26.3");
            assertContains(page, "Java 25");
            assertContains(page, "127.0.0.1");
            assertContains(page, "token");
            assertContains(page, "F8");
        }
        assertContains("CURSEFORGE_PROJECT.md", "proíbem automação");
    }

    private static void assertContains(String file, String text) throws IOException {
        assertTrue(Files.readString(Path.of(file)).contains(text), file + " must contain " + text);
    }
}
