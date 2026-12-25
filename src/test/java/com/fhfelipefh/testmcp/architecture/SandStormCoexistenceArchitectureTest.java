package com.fhfelipefh.testmcp.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SandStormCoexistenceArchitectureTest {

    private static final Pattern INJECTOR = Pattern.compile(
            "@(Inject|Redirect|ModifyArg|ModifyVariable|Overwrite)[^\\r\\n]*\\R\\s*private [^\\r\\n(]* ([\\w$]+)\\(");

    @Test
    void mustNotRegisterContentOrNetworkPayloads() {
        List<String> forbidden = List.of("Registry.register(", "PayloadTypeRegistry", "ServerPlayNetworking",
                "ClientPlayNetworking", "@Redirect", "@Overwrite");
        for (Path path : Sources.production()) {
            String content = Sources.read(path);
            forbidden.forEach(token -> assertFalse(content.contains(token), path + " uses " + token));
        }
    }

    @Test
    void mixinMethodsMustUseModPrefix() {
        for (Path path : Sources.production()) {
            Matcher matcher = INJECTOR.matcher(Sources.read(path));
            while (matcher.find()) {
                assertTrue(matcher.group(2).startsWith("testmcp$"), path + " " + matcher.group(2));
            }
        }
    }

    @Test
    void modMustBeClientOnly() throws IOException {
        String descriptor = Files.readString(Path.of("src", "main", "resources", "fabric.mod.json"));
        assertTrue(descriptor.contains("\"environment\": \"client\""));
    }
}
