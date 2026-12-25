package com.fhfelipefh.testmcp.scenario;

import com.google.gson.Gson;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record PerfBaseline(double fps, double tickMillis, int totalTicks) {

    private static final double TOLERANCE = 0.2;
    private static final double MIN_TICK_DELTA = 2.0;
    private static final int MIN_STEP_DELTA = 20;
    private static final Gson GSON = new Gson();

    public List<String> regressions(PerfBaseline current) {
        List<String> found = new ArrayList<>();
        if (current.fps < fps * (1 - TOLERANCE)) {
            found.add(String.format(Locale.ROOT, "FPS fell from %.1f to %.1f", fps, current.fps));
        }
        if (current.tickMillis > tickMillis * (1 + TOLERANCE) && current.tickMillis - tickMillis > MIN_TICK_DELTA) {
            found.add(String.format(Locale.ROOT, "Tick time rose from %.1f ms to %.1f ms", tickMillis, current.tickMillis));
        }
        if (current.totalTicks > totalTicks * (1 + TOLERANCE) && current.totalTicks - totalTicks > MIN_STEP_DELTA) {
            found.add("Scenario duration rose from " + totalTicks + " to " + current.totalTicks + " ticks");
        }
        return found;
    }

    public static ScenarioReport compare(Path file, ScenarioReport report) {
        PerfBaseline current = new PerfBaseline(report.averageFps(), report.averageTickMillis(), report.totalTicks());
        try {
            if (!Files.exists(file)) {
                if (report.passed()) {
                    Files.createDirectories(file.getParent());
                    Files.writeString(file, GSON.toJson(current));
                }
                return report;
            }
            PerfBaseline baseline = GSON.fromJson(Files.readString(file), PerfBaseline.class);
            return new ScenarioReport(report.scenario(), report.description(), report.passed(), report.startedAt(),
                    report.seed(), report.mods(), report.steps(), report.averageFps(), report.averageTickMillis(),
                    report.totalTicks(), report.passed() ? baseline.regressions(current) : List.of(),
                    report.logExcerpt());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
