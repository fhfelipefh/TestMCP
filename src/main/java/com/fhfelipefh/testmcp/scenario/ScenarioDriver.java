package com.fhfelipefh.testmcp.scenario;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.google.gson.JsonObject;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public interface ScenarioDriver {

    record Check(boolean passed, String detail) {
    }

    record Sample(double fps, double tickMillis) {
    }

    CompletableFuture<ToolResult> command(String command);

    CompletableFuture<ToolResult> action(String tool, JsonObject arguments);

    Check check(JsonObject condition);

    CompletableFuture<Boolean> screenshot(Path target);

    Sample sample();

    List<String> logTail(int lines);
}
