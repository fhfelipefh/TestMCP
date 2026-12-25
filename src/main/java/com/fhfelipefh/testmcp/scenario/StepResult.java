package com.fhfelipefh.testmcp.scenario;

public record StepResult(int index, String kind, boolean passed, String message, int ticks, String screenshot) {
}
