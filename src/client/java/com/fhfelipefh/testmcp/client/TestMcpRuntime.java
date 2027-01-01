package com.fhfelipefh.testmcp.client;

import com.fhfelipefh.testmcp.blueprint.BuildJobs;
import com.fhfelipefh.testmcp.client.companion.Construction;
import com.fhfelipefh.testmcp.client.tool.BlueprintTools;
import com.fhfelipefh.testmcp.client.companion.Blueprints;
import com.fhfelipefh.testmcp.client.companion.Teacher;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.client.companion.ChestWatcher;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import com.fhfelipefh.testmcp.client.companion.Instincts;
import com.fhfelipefh.testmcp.trigger.Recorder;
import com.fhfelipefh.testmcp.client.companion.Companion;
import com.fhfelipefh.testmcp.client.companion.TriggerEngine;
import com.fhfelipefh.testmcp.client.control.InputController;
import com.fhfelipefh.testmcp.client.gui.SetupScreen;
import com.fhfelipefh.testmcp.client.testing.ScenarioService;
import com.fhfelipefh.testmcp.client.tool.ActionTools;
import com.fhfelipefh.testmcp.client.tool.ChatTools;
import com.fhfelipefh.testmcp.client.tool.CompanionTools;
import com.fhfelipefh.testmcp.client.tool.GuiTools;
import com.fhfelipefh.testmcp.client.tool.KnowledgeTools;
import com.fhfelipefh.testmcp.client.tool.QuestTools;
import com.fhfelipefh.testmcp.client.tool.PerceptionTools;
import com.fhfelipefh.testmcp.client.tool.TestTools;
import com.fhfelipefh.testmcp.client.tool.TriggerTools;
import com.fhfelipefh.testmcp.event.EventLog;
import com.fhfelipefh.testmcp.mcp.ClientSession;
import com.fhfelipefh.testmcp.mcp.McpHttpServer;
import com.fhfelipefh.testmcp.mcp.McpProtocol;
import com.fhfelipefh.testmcp.mcp.ToolRegistry;
import com.fhfelipefh.testmcp.memory.NoteStore;
import com.fhfelipefh.testmcp.request.RequestQueue;
import com.fhfelipefh.testmcp.security.AccessToken;
import com.fhfelipefh.testmcp.security.Consent;
import com.fhfelipefh.testmcp.security.ControlState;
import com.fhfelipefh.testmcp.security.TestMcpSettings;
import com.fhfelipefh.testmcp.trigger.TriggerStore;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.mojang.blaze3d.platform.InputConstants;

import java.io.IOException;
import java.nio.file.Path;

public final class TestMcpRuntime {

    public static final String MOD_ID = "testmcp";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final long TOOL_TIMEOUT_SECONDS = 60;

    private static TestMcpRuntime instance;

    private final Path configDirectory = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);
    private final Path dataDirectory = FabricLoader.getInstance().getGameDir().resolve(MOD_ID);
    private final ControlState control = new ControlState(System::currentTimeMillis);
    private final EventLog events = new EventLog();
    private final ToolRegistry registry = new ToolRegistry(control);
    private final InputController input = new InputController();
    private final NoteStore notes = new NoteStore(dataDirectory.resolve("notes.json"));
    private final AccessToken token = AccessToken.loadOrCreate(configDirectory.resolve("token"));
    private final ScenarioService scenarios = new ScenarioService(this);
    private final TestMcpSettings settings = TestMcpSettings.load(configDirectory.resolve("testmcp.json"));
    private final NoteMarkers markers = new NoteMarkers(notes);
    private final ClientSession session = new ClientSession(System::currentTimeMillis);
    private long announcedConnection;
    private final ChestMemory chestMemory = new ChestMemory(dataDirectory.resolve("chests.json"));
    private final Companion companion = new Companion(control,
            new TriggerEngine(new TriggerStore(dataDirectory.resolve("triggers.json")), events,
                    new Instincts(dataDirectory.resolve("instincts.off")),
                    new PlaceStore(dataDirectory.resolve("places.json")), chestMemory));
    private final RequestQueue requests = new RequestQueue();
    private final Recorder recorder = new Recorder();
    private final Teacher teacher = new Teacher();
    private final ChestWatcher chests = new ChestWatcher(chestMemory);
    private Construction construction;
    private McpHttpServer server;
    private String lastScreen = "";
    private boolean humanSeen;

    private TestMcpRuntime() {
    }

    public static TestMcpRuntime get() {
        return instance;
    }

    static void start() {
        instance = new TestMcpRuntime();
        instance.initialize();
    }

    private void initialize() {
        settings.apply(control);
        PerceptionTools.register(this);
        ActionTools.register(this);
        GuiTools.register(this);
        ChatTools.register(this);
        TestTools.register(this);
        CompanionTools.register(this);
        TriggerTools.register(this);
        construction = new Construction(companion, chestMemory,
                new BuildJobs(configDirectory.resolve("builds.json")), this::announce);
        BlueprintTools.register(this);
        KnowledgeTools.register(this);
        QuestTools.register(this);
        companion.register();
        teacher.register();
        chests.register();
        registry.observe(recorder::record);
        companion.triggers().reportFailures(requests::offer);
        TestMcpCommands.register(this);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientReceiveMessageEvents.GAME.register((message, overlay) ->
                events.add(isFailure(message) ? "command_error" : "game", message.getString()));
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, type, time) ->
                events.add("chat", message.getString()));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> stopServer());
        String version = FabricLoader.getInstance().getModContainer(MOD_ID)
                .map(container -> container.getMetadata().getVersion().getFriendlyString()).orElse("dev");
        try {
            server = new McpHttpServer(settings.port(), new McpProtocol(registry, version, TOOL_TIMEOUT_SECONDS, session),
                    token);
            LOGGER.info("TestMCP listening on {}", server.url());
        } catch (IOException exception) {
            LOGGER.error("TestMCP could not listen on port {}", settings.port(), exception);
        }
    }

    private static boolean isFailure(Component message) {
        TextColor color = message.getStyle().getColor();
        return color != null && color.equals(TextColor.fromLegacyFormat(ChatFormatting.RED));
    }

    private void tick(Minecraft minecraft) {
        String screen = minecraft.gui.screen() == null ? "" : minecraft.gui.screen().getClass().getSimpleName();
        if (!screen.equals(lastScreen)) {
            lastScreen = screen;
            events.add("screen", screen);
        }
        if (humanSeen) {
            humanSeen = false;
            input.cancel("Interrupted by the player");
            scenarios.abort("Interrupted by the player");
        }
        input.tick(minecraft);
        scenarios.tick(minecraft);
        markers.tick(minecraft);
        announceClient(minecraft);
    }

    private void announceClient(Minecraft minecraft) {
        session.current().ifPresent(client -> {
            if (minecraft.player != null && client.connection() != announcedConnection) {
                announcedConnection = client.connection();
                minecraft.player.sendOverlayMessage(Component.translatable("testmcp.client.connected", client.name()));
            }
        });
    }

    public Companion companion() {
        return companion;
    }

    public Teacher teacher() {
        return teacher;
    }

    public Recorder recorder() {
        return recorder;
    }

    public ChestMemory chestMemory() {
        return chestMemory;
    }

    public ChestWatcher chests() {
        return chests;
    }

    public RequestQueue requests() {
        return requests;
    }

    public ClientSession session() {
        return session;
    }

    public void humanInput() {
        control.humanInput();
        if (input.busy() || scenarios.running()) {
            humanSeen = true;
        }
    }

    public boolean handleKey(KeyEvent event, int action) {
        if (event.key() == InputConstants.KEY_F8) {
            if (action == InputConstants.PRESS) {
                togglePause();
            }
            return true;
        }
        if (event.key() == InputConstants.KEY_F9) {
            if (action == InputConstants.PRESS) {
                openSetup();
            }
            return true;
        }
        return false;
    }

    public void togglePause() {
        control.setPaused(!control.paused());
        if (control.paused()) {
            input.cancel("Paused by the player");
            scenarios.abort("Paused by the player");
            stopCompanion();
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.player.sendOverlayMessage(Component.translatable(
                    control.paused() ? "testmcp.control.paused" : "testmcp.control.resumed"));
        }
    }

    private void stopCompanion() {
        IntegratedServer integrated = Minecraft.getInstance().getSingleplayerServer();
        if (integrated != null) {
            integrated.execute(() -> companion.cancel("Paused by the player"));
        }
    }

    public void openSetup() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.gui.screen() instanceof SetupScreen)) {
            input.cancel("Setup screen opened");
            minecraft.gui.setScreen(new SetupScreen(this, minecraft.gui.screen()));
        }
    }

    public void setReadOnly(boolean value) {
        control.setReadOnly(value);
        saveSettings();
    }

    public void setConsent(Consent consent, boolean value) {
        control.setConsent(consent, value);
        saveSettings();
    }

    private void saveSettings() {
        TestMcpSettings.capture(settings.port(), control).save(configDirectory.resolve("testmcp.json"));
    }

    private void stopServer() {
        if (server != null) {
            server.close();
        }
    }

    public int port() {
        return server == null ? -1 : server.port();
    }

    public String url() {
        return "http://127.0.0.1:" + settings.port() + McpHttpServer.PATH;
    }

    public AccessToken token() {
        return token;
    }

    public ControlState control() {
        return control;
    }

    public EventLog events() {
        return events;
    }

    public ToolRegistry registry() {
        return registry;
    }

    public InputController input() {
        return input;
    }

    public NoteStore notes() {
        return notes;
    }

    public ScenarioService scenarios() {
        return scenarios;
    }

    public Path routineFiles() {
        return configDirectory().resolve("routines");
    }

    public long savedTokens() {
        long calls = session().calls();
        return companion().triggers().savedTokens(calls == 0 ? 400 : Math.max(1, session().tokens() / calls));
    }

    private void announce(Component message) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> {
            if (minecraft.player != null) {
                minecraft.player.sendSystemMessage(message);
            }
        });
    }

    public Construction construction() {
        return construction;
    }

    public Blueprints blueprints() {
        return new Blueprints(configDirectory().resolve("blueprints"),
                FabricLoader.getInstance().getGameDir().resolve("schematics"));
    }

    public Path configDirectory() {
        return configDirectory;
    }

    public Path dataDirectory() {
        return dataDirectory;
    }
}
