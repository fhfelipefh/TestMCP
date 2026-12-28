package com.fhfelipefh.testmcp.client.testing;

import java.nio.file.Files;
import java.io.UncheckedIOException;
import java.io.IOException;
import net.minecraft.server.MinecraftServer;
import com.fhfelipefh.testmcp.scenario.ScenarioParser;
import com.fhfelipefh.testmcp.scenario.RecipeScenario;
import com.fhfelipefh.testmcp.client.companion.Recipes;
import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.scenario.PerfBaseline;
import com.fhfelipefh.testmcp.scenario.ReportWriter;
import com.fhfelipefh.testmcp.scenario.Scenario;
import com.fhfelipefh.testmcp.scenario.ScenarioReport;
import com.fhfelipefh.testmcp.scenario.ScenarioRunner;
import com.fhfelipefh.testmcp.scenario.StepResult;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class ScenarioService {

    private enum Phase {
        IDLE,
        LEAVING,
        SETTLING,
        RUNNING
    }

    private static final int SETTLE_TICKS = 100;
    private static final int LOAD_TIMEOUT_TICKS = 2400;

    private final TestMcpRuntime runtime;
    private Phase phase = Phase.IDLE;
    private Scenario scenario;
    private String runId = "";
    private String worldName = "";
    private int ticks;
    private int settled;
    private ScenarioRunner runner;
    private ScenarioReport lastReport;
    private String failure;

    public ScenarioService(TestMcpRuntime runtime) {
        this.runtime = runtime;
    }

    public ScenarioLibrary library() {
        return new ScenarioLibrary(runtime.configDirectory().resolve("scenarios"));
    }

    public String generateRecipes(MinecraftServer server, String namespace) {
        List<RecipeScenario.Entry> entries = Recipes.entries(server);
        String json = RecipeScenario.json(namespace,
                !namespace.equals("minecraft") && FabricLoader.getInstance().isModLoaded(namespace), entries);
        ScenarioParser.parse(json);
        Path file = runtime.configDirectory().resolve("scenarios").resolve(RecipeScenario.id(namespace) + ".json");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, json);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return RecipeScenario.id(namespace) + " (" + RecipeScenario.count(namespace, entries) + ")";
    }

    public Path reports() {
        return runtime.dataDirectory().resolve("reports");
    }

    public boolean running() {
        return phase != Phase.IDLE;
    }

    public String startById(String id) {
        return start(library().find(id));
    }

    public String start(Scenario next) {
        Minecraft minecraft = Minecraft.getInstance();
        if (running()) {
            throw new IllegalStateException("A scenario is already running: " + runId);
        }
        if (runtime.control().paused() || runtime.control().readOnly()) {
            throw new IllegalStateException("Scenarios need control: not paused and not read-only");
        }
        if (minecraft.level != null && minecraft.getSingleplayerServer() == null) {
            throw new IllegalStateException("Leave the multiplayer server first");
        }
        List<String> missing = next.requiredMods().stream()
                .filter(mod -> !FabricLoader.getInstance().isModLoaded(mod)).toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Missing mods: " + String.join(", ", missing));
        }
        scenario = next;
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        runId = next.id() + "-" + stamp;
        worldName = ScratchWorlds.PREFIX + stamp;
        runner = null;
        lastReport = null;
        failure = null;
        ticks = 0;
        settled = 0;
        phase = Phase.LEAVING;
        return runId;
    }

    public void tick(Minecraft minecraft) {
        switch (phase) {
            case IDLE -> {
            }
            case LEAVING -> {
                if (minecraft.level != null) {
                    ScratchWorlds.leave(minecraft);
                    return;
                }
                phase = Phase.SETTLING;
                ScratchWorlds.create(minecraft, worldName, scenario.seed(), scenario.natural());
            }
            case SETTLING -> settle(minecraft);
            case RUNNING -> run(minecraft);
        }
    }

    private void settle(Minecraft minecraft) {
        if (++ticks > LOAD_TIMEOUT_TICKS) {
            stop("The scratch world did not load");
            return;
        }
        if (!inScratchWorld(minecraft) || minecraft.gui.screen() != null) {
            settled = 0;
            return;
        }
        if (++settled >= SETTLE_TICKS) {
            runner = new ScenarioRunner(scenario, new ClientScenarioDriver(runtime), reports().resolve(runId), mods());
            phase = Phase.RUNNING;
        }
    }

    private void run(Minecraft minecraft) {
        if (!inScratchWorld(minecraft)) {
            stop("Left the scratch world");
            return;
        }
        runner.tick();
        if (runner.report() != null) {
            complete(minecraft);
        }
    }

    private boolean inScratchWorld(Minecraft minecraft) {
        return minecraft.player != null && minecraft.getSingleplayerServer() != null
                && minecraft.getSingleplayerServer().getWorldData().getLevelName().equals(worldName);
    }

    public void abort(String reason) {
        if (phase == Phase.RUNNING && inScratchWorld(Minecraft.getInstance())) {
            runner.abort(reason);
            complete(Minecraft.getInstance());
        } else if (running()) {
            stop(reason);
        }
    }

    private void stop(String reason) {
        failure = reason;
        phase = Phase.IDLE;
    }

    private void complete(Minecraft minecraft) {
        lastReport = PerfBaseline.compare(runtime.dataDirectory().resolve("baselines")
                .resolve(scenario.id() + "-" + scenario.fingerprint() + ".json"), runner.report());
        ReportWriter.write(reports().resolve(runId), lastReport);
        phase = Phase.IDLE;
        if (minecraft.player != null) {
            minecraft.player.sendSystemMessage(Component.translatable(
                    lastReport.passed() ? "testmcp.scenario.passed" : "testmcp.scenario.failed", runId));
        }
    }

    public JsonObject status() {
        JsonObject json = new JsonObject();
        json.addProperty("run", runId);
        json.addProperty("phase", phase.name());
        if (runner != null) {
            json.addProperty("step", runner.currentStep());
        }
        if (failure != null) {
            json.addProperty("error", failure);
        }
        if (lastReport != null) {
            json.addProperty("passed", lastReport.passed());
            json.addProperty("report", reports().resolve(runId).toString());
            JsonArray steps = new JsonArray();
            for (StepResult step : lastReport.steps()) {
                if (!step.passed()) {
                    JsonObject entry = new JsonObject();
                    entry.addProperty("step", step.index());
                    entry.addProperty("reason", step.message());
                    steps.add(entry);
                }
            }
            json.add("failures", steps);
            JsonArray regressions = new JsonArray();
            lastReport.regressions().forEach(regressions::add);
            json.add("performanceRegressions", regressions);
        }
        return json;
    }

    private static Map<String, String> mods() {
        Map<String, String> mods = new TreeMap<>();
        FabricLoader.getInstance().getAllMods().forEach(mod -> {
            if (!mod.getMetadata().getId().startsWith("fabric")) {
                mods.put(mod.getMetadata().getId(), mod.getMetadata().getVersion().getFriendlyString());
            }
        });
        return mods;
    }
}
