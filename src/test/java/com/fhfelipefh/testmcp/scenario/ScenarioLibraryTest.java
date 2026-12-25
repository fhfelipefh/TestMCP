package com.fhfelipefh.testmcp.scenario;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScenarioLibraryTest {

    @Test
    void everyIndexedScenarioMustParseAndMatchItsFileName() throws IOException {
        Path root = Path.of("src", "main", "resources", "testmcp_scenarios");
        for (String file : Files.readAllLines(root.resolve("index.txt"))) {
            Scenario scenario = ScenarioParser.parse(Files.readString(root.resolve(file)));
            assertEquals(file, scenario.id() + ".json");
        }
    }
}
