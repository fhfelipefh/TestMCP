package com.fhfelipefh.testmcp.client.testing;

import com.fhfelipefh.testmcp.scenario.Scenario;
import com.fhfelipefh.testmcp.scenario.ScenarioParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public class ScenarioLibrary {

    private static final String ROOT = "/testmcp_scenarios/";

    private final Path userDirectory;

    public ScenarioLibrary(Path userDirectory) {
        this.userDirectory = userDirectory;
    }

    public List<String> ids() {
        return List.copyOf(all().keySet());
    }

    public Map<String, Scenario> all() {
        Map<String, Scenario> scenarios = new LinkedHashMap<>();
        for (String entry : read(ROOT + "index.txt").split("\\R")) {
            if (!entry.isBlank()) {
                add(scenarios, read(ROOT + entry.strip()));
            }
        }
        if (Files.isDirectory(userDirectory)) {
            try (Stream<Path> files = Files.list(userDirectory)) {
                files.filter(file -> file.toString().endsWith(".json")).sorted().forEach(file -> {
                    try {
                        add(scenarios, Files.readString(file));
                    } catch (IOException exception) {
                        throw new UncheckedIOException(exception);
                    }
                });
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }
        return scenarios;
    }

    public Scenario find(String id) {
        Scenario scenario = all().get(id);
        if (scenario == null) {
            throw new IllegalArgumentException("Unknown scenario " + id);
        }
        return scenario;
    }

    private static void add(Map<String, Scenario> scenarios, String json) {
        Scenario scenario = ScenarioParser.parse(json);
        scenarios.put(scenario.id(), scenario);
    }

    private static String read(String resource) {
        try (InputStream stream = ScenarioLibrary.class.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new IllegalStateException("Missing resource " + resource);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
