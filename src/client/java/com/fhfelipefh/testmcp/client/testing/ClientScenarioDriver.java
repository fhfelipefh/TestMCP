package com.fhfelipefh.testmcp.client.testing;

import java.util.stream.Collectors;
import java.util.TreeSet;
import java.util.Optional;
import java.util.ArrayList;
import net.minecraft.client.server.IntegratedServer;
import com.fhfelipefh.testmcp.client.companion.Items;
import com.fhfelipefh.testmcp.client.companion.Recipes;
import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.client.tool.ChatTools;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.scenario.ScenarioDriver;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

class ClientScenarioDriver implements ScenarioDriver {

    private static final Set<String> RECURSIVE = Set.of("run_scenario", "fuzz");

    private final TestMcpRuntime runtime;
    private final long firstEvent;

    ClientScenarioDriver(TestMcpRuntime runtime) {
        this.runtime = runtime;
        this.firstEvent = runtime.events().lastSequence();
    }

    @Override
    public CompletableFuture<ToolResult> command(String command) {
        return ChatTools.run(runtime, Minecraft.getInstance(), command);
    }

    @Override
    public CompletableFuture<ToolResult> action(String tool, JsonObject arguments) {
        if (RECURSIVE.contains(tool)) {
            return CompletableFuture.completedFuture(ToolResult.fail("Scenarios cannot start scenarios"));
        }
        return runtime.registry().call(tool, arguments);
    }

    @Override
    public Check check(JsonObject condition) {
        Minecraft minecraft = Minecraft.getInstance();
        String type = condition.has("type") ? condition.get("type").getAsString() : "";
        boolean negate = condition.has("negate") && condition.get("negate").getAsBoolean();
        Check check = switch (type) {
            case "block" -> block(minecraft, condition);
            case "recipe" -> recipe(minecraft, condition);
            case "entity" -> entity(minecraft, condition);
            case "inventory" -> inventory(minecraft, condition);
            case "chat" -> chat(condition.get("contains").getAsString());
            case "event" -> event(condition.get("event").getAsString(), condition.get("contains").getAsString());
            case "screen" -> screen(minecraft, condition.get("name").getAsString());
            case "player_alive" -> new Check(minecraft.player.isAlive(), "player alive");
            default -> null;
        };
        if (check == null) {
            return new Check(false, "Unknown assertion type " + type);
        }
        return negate ? new Check(!check.passed(), "not " + check.detail()) : check;
    }

    private static Check block(Minecraft minecraft, JsonObject condition) {
        BlockPos position = new BlockPos(condition.get("x").getAsInt(), condition.get("y").getAsInt(),
                condition.get("z").getAsInt());
        String expected = condition.get("id").getAsString();
        String found = BuiltInRegistries.BLOCK.getKey(minecraft.level.getBlockState(position).getBlock()).toString();
        return new Check(found.equals(expected),
                "block at " + position.toShortString() + " is " + found + ", expected " + expected);
    }

    private static Check recipe(Minecraft minecraft, JsonObject condition) {
        String item = condition.get("item").getAsString();
        Set<String> expected = new TreeSet<>();
        condition.getAsJsonArray("ingredients").forEach(element -> expected.add(element.getAsString()));
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (server == null) {
            return new Check(false, "recipes need a single player world");
        }
        List<String> found = new ArrayList<>();
        for (Recipes.Recipe recipe : Recipes.crafting(server)) {
            if (!Items.id(recipe.sample().getItem()).equals(item)) {
                continue;
            }
            List<Set<String>> slots = recipe.slots().stream().flatMap(Optional::stream)
                    .map(ingredient -> ingredient.items().map(holder -> Items.id(holder.value()))
                            .collect(Collectors.toSet()))
                    .toList();
            Set<String> used = new TreeSet<>();
            slots.forEach(used::addAll);
            boolean fits = slots.stream().allMatch(slot -> slot.stream().anyMatch(expected::contains))
                    && used.containsAll(expected);
            if (fits) {
                return new Check(true, "recipe of " + item);
            }
            found.add(used.toString());
        }
        return new Check(false, "recipe of " + item + " expected " + expected + ", found " + found);
    }

    private static Check entity(Minecraft minecraft, JsonObject condition) {
        String type = condition.get("id").getAsString();
        int min = condition.has("min") ? condition.get("min").getAsInt() : 1;
        int max = condition.has("max") ? condition.get("max").getAsInt() : Integer.MAX_VALUE;
        double radius = condition.has("radius") ? condition.get("radius").getAsDouble() : 64;
        int count = 0;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            double x = condition.has("x") ? condition.get("x").getAsDouble() : minecraft.player.getX();
            double y = condition.has("y") ? condition.get("y").getAsDouble() : minecraft.player.getY();
            double z = condition.has("z") ? condition.get("z").getAsDouble() : minecraft.player.getZ();
            if (BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals(type)
                    && entity.distanceToSqr(x, y, z) <= radius * radius) {
                count++;
            }
        }
        return new Check(count >= min && count <= max,
                count + " " + type + " found, expected " + min + " to " + (max == Integer.MAX_VALUE ? "any" : max));
    }

    private static Check inventory(Minecraft minecraft, JsonObject condition) {
        String item = condition.get("id").getAsString();
        int min = condition.has("min") ? condition.get("min").getAsInt() : 1;
        int count = 0;
        for (int i = 0; i < minecraft.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = minecraft.player.getInventory().getItem(i);
            if (BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(item)) {
                count += stack.getCount();
            }
        }
        return new Check(count >= min, count + " " + item + " in inventory, expected " + min);
    }

    private Check chat(String text) {
        boolean found = runtime.events().contains("chat", text, firstEvent)
                || runtime.events().contains("game", text, firstEvent);
        return new Check(found, "chat containing " + text);
    }

    private Check event(String type, String text) {
        return new Check(runtime.events().contains(type, text, firstEvent), type + " containing " + text);
    }

    private static Check screen(Minecraft minecraft, String name) {
        String open = minecraft.gui.screen() == null ? "" : minecraft.gui.screen().getClass().getSimpleName();
        return new Check(open.equals(name), "screen is '" + open + "', expected '" + name + "'");
    }

    @Override
    public CompletableFuture<Boolean> screenshot(Path target) {
        return ChatTools.capture(Minecraft.getInstance(), target);
    }

    @Override
    public Sample sample() {
        Minecraft minecraft = Minecraft.getInstance();
        double tick = minecraft.getSingleplayerServer() == null ? 0
                : minecraft.getSingleplayerServer().getCurrentSmoothedTickTime();
        return new Sample(minecraft.getFps(), tick);
    }

    @Override
    public List<String> logTail(int lines) {
        Path log = Minecraft.getInstance().gameDirectory.toPath().resolve("logs").resolve("latest.log");
        try {
            List<String> all = Files.readAllLines(log);
            String home = System.getProperty("user.home");
            return all.subList(Math.max(0, all.size() - lines), all.size()).stream()
                    .map(line -> line.replace(home, "~")).toList();
        } catch (IOException exception) {
            return List.of("Log unavailable: " + exception.getClass().getSimpleName());
        }
    }
}
