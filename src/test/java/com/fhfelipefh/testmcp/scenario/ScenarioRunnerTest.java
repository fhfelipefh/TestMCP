package com.fhfelipefh.testmcp.scenario;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScenarioRunnerTest {

    private static final class FakeDriver implements ScenarioDriver {
        private int checks;

        @Override
        public CompletableFuture<ToolResult> command(String command) {
            return CompletableFuture.completedFuture(command.startsWith("bad")
                    ? ToolResult.fail(command) : ToolResult.ok(command));
        }

        @Override
        public CompletableFuture<ToolResult> action(String tool, JsonObject arguments) {
            return CompletableFuture.completedFuture(ToolResult.ok(tool));
        }

        @Override
        public Check check(JsonObject condition) {
            return new Check(++checks >= condition.get("after").getAsInt(), "check " + checks);
        }

        @Override
        public CompletableFuture<Boolean> screenshot(Path target) {
            return CompletableFuture.completedFuture(true);
        }

        @Override
        public Sample sample() {
            return new Sample(60, 5);
        }

        @Override
        public List<String> logTail(int lines) {
            return List.of("<log>");
        }
    }

    private static ScenarioReport run(String json, Path directory) {
        ScenarioRunner runner = new ScenarioRunner(ScenarioParser.parse(json), new FakeDriver(), directory, Map.of());
        for (int i = 0; i < 1000 && runner.report() == null; i++) {
            runner.tick();
        }
        return runner.report();
    }

    @Test
    void waitsForConditionAndPasses(@TempDir Path directory) {
        ScenarioReport report = run("{\"id\":\"a\",\"steps\":[{\"command\":\"x\"},{\"wait_ticks\":3},"
                + "{\"wait_for\":{\"after\":5}},{\"screenshot\":\"s\"}]}", directory);
        assertTrue(report.passed());
        assertEquals(4, report.steps().size());
    }

    @Test
    void timesOutAndReportsFailedStep(@TempDir Path directory) throws IOException {
        ScenarioReport report = run("{\"id\":\"b\",\"steps\":[{\"wait_for\":{\"after\":99},\"timeout_ticks\":4}]}",
                directory);
        assertFalse(report.passed());
        ReportWriter.write(directory, report);
        assertTrue(Files.readString(directory.resolve("junit.xml")).contains("<failure message=\"Timeout"));
        assertTrue(Files.readString(directory.resolve("report.html")).contains("&lt;log&gt;"));
    }

    @Test
    void failedCommandFailsTheStepUnlessAllowed(@TempDir Path directory) {
        assertFalse(run("{\"id\":\"c\",\"steps\":[{\"command\":\"bad\"}]}", directory).passed());
        assertTrue(run("{\"id\":\"d\",\"steps\":[{\"command\":\"bad\",\"allow_failure\":true}]}", directory)
                .passed());
    }

    @Test
    void rejectsUnsafeNames() {
        assertThrows(IllegalArgumentException.class,
                () -> ScenarioParser.parse("{\"id\":\"../x\",\"steps\":[{\"wait_ticks\":1}]}"));
        assertThrows(IllegalArgumentException.class,
                () -> ScenarioParser.parse("{\"id\":\"x\",\"steps\":[{\"screenshot\":\"../../x\"}]}"));
    }

    @Test
    void fuzzingIsReproducibleBySeed() {
        List<String> blocks = List.of("minecraft:stone", "minecraft:sand");
        assertEquals(Fuzzer.generate("block", 7, 20, blocks), Fuzzer.generate("block", 7, 20, blocks));
    }

    @Test
    void performanceRegressionIsDetected() {
        PerfBaseline baseline = new PerfBaseline(100, 10, 200);
        assertTrue(baseline.regressions(new PerfBaseline(95, 11, 205)).isEmpty());
        assertEquals(2, baseline.regressions(new PerfBaseline(50, 20, 200)).size());
    }
}
