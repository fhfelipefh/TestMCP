package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.security.Consent;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;

import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Function;

final class Tools {

    private Tools() {
    }

    static void add(TestMcpRuntime runtime, String name, String description, JsonObject schema, boolean mutating,
                    Consent consent, BiFunction<Minecraft, JsonObject, CompletableFuture<ToolResult>> body) {
        runtime.registry().register(new ToolSpec(name, description, schema, mutating, consent,
                arguments -> onClient(minecraft -> body.apply(minecraft, arguments))));
    }

    static void inWorld(TestMcpRuntime runtime, String name, String description, JsonObject schema, boolean mutating,
                        Consent consent, BiFunction<Minecraft, JsonObject, CompletableFuture<ToolResult>> body) {
        add(runtime, name, description, schema, mutating, consent, (minecraft, arguments) -> {
            if (minecraft.player == null || minecraft.level == null || minecraft.gameMode == null) {
                return done(ToolResult.fail("Not in a world"));
            }
            return body.apply(minecraft, arguments);
        });
    }

    static CompletableFuture<ToolResult> done(ToolResult result) {
        return CompletableFuture.completedFuture(result);
    }

    static CompletableFuture<ToolResult> ok(String text) {
        return done(ToolResult.ok(text));
    }

    static CompletableFuture<ToolResult> fail(String text) {
        return done(ToolResult.fail(text));
    }

    static int integer(JsonObject arguments, String name, int fallback) {
        return arguments.has(name) ? arguments.get(name).getAsInt() : fallback;
    }

    static double number(JsonObject arguments, String name, double fallback) {
        return arguments.has(name) ? arguments.get(name).getAsDouble() : fallback;
    }

    static boolean flag(JsonObject arguments, String name) {
        return arguments.has(name) && arguments.get(name).getAsBoolean();
    }

    static String text(JsonObject arguments, String name) {
        if (!arguments.has(name)) {
            throw new IllegalArgumentException("Missing argument " + name);
        }
        return arguments.get(name).getAsString();
    }

    private static CompletableFuture<ToolResult> onClient(Function<Minecraft, CompletableFuture<ToolResult>> body) {
        Minecraft minecraft = Minecraft.getInstance();
        CompletableFuture<ToolResult> result = new CompletableFuture<>();
        minecraft.execute(() -> {
            try {
                body.apply(minecraft).whenComplete((value, error) -> {
                    if (error == null) {
                        result.complete(value);
                    } else {
                        result.completeExceptionally(error);
                    }
                });
            } catch (RuntimeException exception) {
                result.complete(ToolResult.fail(String.valueOf(exception.getMessage())));
            }
        });
        return result;
    }
}
