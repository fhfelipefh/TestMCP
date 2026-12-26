package com.fhfelipefh.testmcp.client.gui;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.security.ConnectionProbe;
import com.fhfelipefh.testmcp.security.Consent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public class SetupScreen extends Screen {

    private static final int WIDTH = 260;
    private static final int HALF = 128;
    private static final int ROW = 22;

    private final TestMcpRuntime runtime;
    private final Screen parent;
    private Component status = Component.translatable("testmcp.setup.hint");

    public SetupScreen(TestMcpRuntime runtime, Screen parent) {
        super(Component.translatable("testmcp.setup.title"));
        this.runtime = runtime;
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = width / 2 - WIDTH / 2;
        int top = 62;
        button("testmcp.setup.copy_claude", left, top, WIDTH, () -> copy("claude mcp add --transport http testmcp "
                + runtime.url() + " --header \"Authorization: Bearer " + runtime.token().value() + "\""));
        button("testmcp.setup.copy_json", left, top + ROW, WIDTH, () -> copy("{\"mcpServers\":{\"testmcp\":{"
                + "\"type\":\"http\",\"url\":\"" + runtime.url() + "\",\"headers\":{\"Authorization\":\"Bearer "
                + runtime.token().value() + "\"}}}}"));
        button("testmcp.setup.test", left, top + ROW * 2, WIDTH, this::testConnection);
        toggle("testmcp.setup.read_only", runtime.control().readOnly(), left, top + ROW * 3, HALF,
                () -> runtime.setReadOnly(!runtime.control().readOnly()));
        toggle("testmcp.consent.companion", runtime.control().granted(Consent.COMPANION), left + HALF + 4,
                top + ROW * 3, HALF,
                () -> runtime.setConsent(Consent.COMPANION, !runtime.control().granted(Consent.COMPANION)));
        int index = 0;
        for (Consent consent : Consent.values()) {
            if (consent == Consent.NONE || consent == Consent.COMPANION) {
                continue;
            }
            toggle("testmcp.consent." + consent.name().toLowerCase(Locale.ROOT), runtime.control().granted(consent),
                    left + (index % 2) * (HALF + 4), top + ROW * (4 + index / 2), HALF,
                    () -> runtime.setConsent(consent, !runtime.control().granted(consent)));
            index++;
        }
        button("gui.done", left, top + ROW * 6 + 4, WIDTH, this::onClose);
    }

    private void button(String key, int x, int y, int buttonWidth, Runnable action) {
        addRenderableWidget(Button.builder(Component.translatable(key), pressed -> action.run())
                .bounds(x, y, buttonWidth, 20).build());
    }

    private void toggle(String key, boolean value, int x, int y, int buttonWidth, Runnable action) {
        Component label = Component.translatable(key,
                Component.translatable(value ? "testmcp.state.on" : "testmcp.state.off"));
        addRenderableWidget(Button.builder(label, pressed -> {
            action.run();
            rebuildWidgets();
        }).bounds(x, y, buttonWidth, 20).build());
    }

    private void copy(String text) {
        minecraft.keyboardHandler.setClipboard(text);
        status = Component.translatable("testmcp.setup.copied");
    }

    private void testConnection() {
        status = Component.translatable("testmcp.setup.testing");
        CompletableFuture.supplyAsync(() -> {
            try {
                return ConnectionProbe.status(runtime.port(), runtime.token()) == 200;
            } catch (IOException | IllegalArgumentException exception) {
                return false;
            }
        }).thenAccept(ok -> minecraft.execute(() ->
                status = Component.translatable(ok ? "testmcp.setup.test_ok" : "testmcp.setup.test_failed")));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, 16, 0xFFFFFFFF);
        graphics.centeredText(font, Component.literal(runtime.url()), width / 2, 32, 0xFFA0A0A0);
        graphics.centeredText(font, status, width / 2, 46, 0xFFFFFF55);
        Component client = runtime.session().current()
                .map(current -> Component.translatable("testmcp.setup.client_connected", current.name(),
                        current.secondsIdle()))
                .orElseGet(() -> Component.translatable("testmcp.setup.client_none"));
        graphics.centeredText(font, client, width / 2, 62 + ROW * 7 + 6, 0xFF2EE6A6);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
