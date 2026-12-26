package com.fhfelipefh.testmcp.mcp;

import java.util.function.BiConsumer;
import com.fhfelipefh.testmcp.security.ControlState;
import com.google.gson.JsonObject;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public class ToolRegistry {

    private final Map<String, ToolSpec> tools = new LinkedHashMap<>();
    private final ControlState control;

    public ToolRegistry(ControlState control) {
        this.control = control;
    }

    private BiConsumer<String, JsonObject> observer = (name, arguments) -> {
    };

    public void observe(BiConsumer<String, JsonObject> listener) {
        observer = listener;
    }

    public void register(ToolSpec spec) {
        if (tools.putIfAbsent(spec.name(), spec) != null) {
            throw new IllegalStateException("Duplicate tool " + spec.name());
        }
    }

    public Collection<ToolSpec> tools() {
        return tools.values();
    }

    public CompletableFuture<ToolResult> call(String name, JsonObject arguments) {
        ToolSpec spec = tools.get(name);
        if (spec == null) {
            return CompletableFuture.completedFuture(ToolResult.fail("Unknown tool " + name));
        }
        Optional<String> refusal = control.refusal(spec.mutating(), spec.consent());
        if (refusal.isPresent()) {
            return CompletableFuture.completedFuture(ToolResult.fail(refusal.get()));
        }
        try {
            CompletableFuture<ToolResult> outcome = spec.handler().call(arguments);
            outcome.thenAccept(result -> {
                if (!result.error()) {
                    observer.accept(name, arguments);
                }
            });
            return outcome;
        } catch (RuntimeException exception) {
            return CompletableFuture.completedFuture(ToolResult.fail(String.valueOf(exception.getMessage())));
        }
    }
}
