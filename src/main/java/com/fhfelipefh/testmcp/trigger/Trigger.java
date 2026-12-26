package com.fhfelipefh.testmcp.trigger;

import java.util.List;

public record Trigger(String name, Condition when, List<Step> actions, int priority, int cooldownSeconds) {

    public record Condition(String type, String target, int radius, int value, String around) {
    }

    public record Step(String action, String item, int count, int x, int y, int z, String message) {
    }
}
