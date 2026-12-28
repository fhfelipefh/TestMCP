package com.fhfelipefh.testmcp.scenario;

import com.google.gson.JsonObject;

import java.util.List;

public record Scenario(String id, String description, List<String> requiredMods, long seed, boolean natural,
                       List<Step> steps) {

    public String fingerprint() {
        StringBuilder text = new StringBuilder();
        steps.forEach(step -> text.append(step.kind().name()).append(step.text()).append(step.data())
                .append(step.ticks()));
        return Integer.toHexString(text.toString().hashCode());
    }

    public record Step(Kind kind, String text, JsonObject data, int ticks) {
    }

    public enum Kind {
        COMMAND,
        ACTION,
        WAIT,
        ASSERT,
        WAIT_FOR,
        SCREENSHOT
    }
}
