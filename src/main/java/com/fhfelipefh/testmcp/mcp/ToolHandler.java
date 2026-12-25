package com.fhfelipefh.testmcp.mcp;

import com.google.gson.JsonObject;

import java.util.concurrent.CompletableFuture;

@FunctionalInterface
public interface ToolHandler {

    CompletableFuture<ToolResult> call(JsonObject arguments);
}
