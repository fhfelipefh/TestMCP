package com.fhfelipefh.testmcp.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BuildsLikeAPlayerArchitectureTest {

    private static final Path COMPANION = Path.of("src/client/java/com/fhfelipefh/testmcp/client/companion");

    @Test
    void theCompanionNeverWritesBlocksIntoTheWorld() throws IOException {
        try (Stream<Path> files = Files.walk(COMPANION)) {
            List<String> offenders = files.filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> read(file).matches("(?s).*\\b(setBlock|setBlockAndUpdate)\\(.*"))
                    .map(Path::toString).toList();
            assertEquals(List.of(), offenders);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
