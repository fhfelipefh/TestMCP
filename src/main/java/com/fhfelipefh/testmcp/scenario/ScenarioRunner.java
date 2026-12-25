package com.fhfelipefh.testmcp.scenario;

import com.fhfelipefh.testmcp.mcp.ToolResult;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public class ScenarioRunner {

    private static final int LOG_LINES = 40;
    private static final int ACTION_TIMEOUT_TICKS = 1200;

    private final Scenario scenario;
    private final ScenarioDriver driver;
    private final Path directory;
    private final Map<String, String> mods;
    private final List<StepResult> results = new ArrayList<>();
    private final String startedAt = Instant.now().toString();

    private int index;
    private int stepTicks;
    private int totalTicks;
    private double fpsSum;
    private double tickSum;
    private CompletableFuture<ToolResult> pending;
    private CompletableFuture<Boolean> capture;
    private ScenarioReport report;

    public ScenarioRunner(Scenario scenario, ScenarioDriver driver, Path directory, Map<String, String> mods) {
        this.scenario = scenario;
        this.driver = driver;
        this.directory = directory;
        this.mods = mods;
    }

    public Scenario scenario() {
        return scenario;
    }

    public int currentStep() {
        return index;
    }

    public ScenarioReport report() {
        return report;
    }

    public void tick() {
        if (report != null) {
            return;
        }
        ScenarioDriver.Sample sample = driver.sample();
        fpsSum += sample.fps();
        tickSum += sample.tickMillis();
        totalTicks++;
        stepTicks++;
        Scenario.Step step = scenario.steps().get(index);
        switch (step.kind()) {
            case COMMAND -> await(step, () -> driver.command(step.text()));
            case ACTION -> await(step, () -> driver.action(step.text(), step.data()));
            case WAIT -> {
                if (stepTicks >= step.ticks()) {
                    pass(step, "waited", null);
                }
            }
            case ASSERT -> {
                ScenarioDriver.Check check = driver.check(step.data());
                if (check.passed()) {
                    pass(step, check.detail(), null);
                } else {
                    fail(step, check.detail());
                }
            }
            case WAIT_FOR -> {
                ScenarioDriver.Check check = driver.check(step.data());
                if (check.passed()) {
                    pass(step, check.detail(), null);
                } else if (stepTicks >= step.ticks()) {
                    fail(step, "Timeout: " + check.detail());
                }
            }
            case SCREENSHOT -> screenshot(step);
        }
    }

    public void abort(String reason) {
        if (report == null) {
            fail(scenario.steps().get(index), reason);
        }
    }

    private void await(Scenario.Step step, Supplier<CompletableFuture<ToolResult>> start) {
        if (pending == null) {
            pending = start.get();
        }
        if (pending.isDone()) {
            ToolResult result = pending.join();
            if (result.error() && !step.data().has("allow_failure")) {
                fail(step, result.text());
            } else {
                pass(step, result.text(), null);
            }
        } else if (stepTicks >= ACTION_TIMEOUT_TICKS) {
            fail(step, "Action timed out");
        }
    }

    private void screenshot(Scenario.Step step) {
        String file = index + "-" + step.text() + ".png";
        if (capture == null) {
            capture = driver.screenshot(directory.resolve(file));
        }
        if (capture.isDone()) {
            if (capture.join()) {
                pass(step, "captured", file);
            } else {
                fail(step, "Screenshot failed");
            }
        } else if (stepTicks >= ACTION_TIMEOUT_TICKS) {
            fail(step, "Screenshot timed out");
        }
    }

    private void pass(Scenario.Step step, String message, String screenshot) {
        results.add(new StepResult(index, step.kind().name(), true, message, stepTicks, screenshot));
        index++;
        stepTicks = 0;
        pending = null;
        capture = null;
        if (index >= scenario.steps().size()) {
            finish(true, List.of());
        }
    }

    private void fail(Scenario.Step step, String message) {
        String file = "failure.png";
        driver.screenshot(directory.resolve(file));
        results.add(new StepResult(index, step.kind().name(), false, message, stepTicks, file));
        finish(false, driver.logTail(LOG_LINES));
    }

    private void finish(boolean passed, List<String> log) {
        double count = Math.max(1, totalTicks);
        report = new ScenarioReport(scenario.id(), scenario.description(), passed, startedAt, scenario.seed(), mods,
                List.copyOf(results), fpsSum / count, tickSum / count, totalTicks, List.of(), log);
    }
}
