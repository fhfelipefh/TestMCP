package com.fhfelipefh.testmcp.architecture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class Sources {

    private static final Pattern REGISTRATION = Pattern.compile("\\(runtime,\\s*\"([a-z][a-z0-9_]+)\"");

    private Sources() {
    }

    static List<String> tools() {
        return production().stream().flatMap(path -> REGISTRATION.matcher(read(path)).results())
                .map(match -> match.group(1)).distinct().sorted().toList();
    }

    static List<Path> production() {
        return Stream.concat(walk(Path.of("src", "main", "java")), walk(Path.of("src", "client", "java"))).toList();
    }

    static String read(Path path) {
        try {
            return Files.readString(path);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static Stream<Path> walk(Path root) {
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(path -> path.toString().endsWith(".java")).toList().stream();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
