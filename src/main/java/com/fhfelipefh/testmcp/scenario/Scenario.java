package com.fhfelipefh.testmcp.scenario;

import com.google.gson.JsonObject;

import java.util.List;

public record Scenario(String id, String description, List<String> requiredMods, long seed, List<Step> steps) {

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
