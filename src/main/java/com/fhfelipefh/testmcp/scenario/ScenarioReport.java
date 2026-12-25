package com.fhfelipefh.testmcp.scenario;

import java.util.List;
import java.util.Map;

public record ScenarioReport(String scenario, String description, boolean passed, String startedAt, long seed,
                             Map<String, String> mods, List<StepResult> steps, double averageFps,
                             double averageTickMillis, int totalTicks, List<String> regressions,
                             List<String> logExcerpt) {
}
