package com.fhfelipefh.testmcp.client.gui;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.client.companion.TriggerEngine;
import com.fhfelipefh.testmcp.trigger.Phrases;
import com.fhfelipefh.testmcp.trigger.Trigger;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.List;

public class RoutinesScreen extends Screen {

    private static final int WIDTH = 300;
    private static final int ROW = 22;
    private static final int PAGE = 6;
    private static final int TOP = 40;

    private final TestMcpRuntime runtime;
    private List<Trigger> shown = List.of();
    private int page;
    private int total;

    public RoutinesScreen(TestMcpRuntime runtime) {
        super(Component.translatable("testmcp.panel.title"));
        this.runtime = runtime;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        IntegratedServer server = minecraft.getSingleplayerServer();
        TriggerEngine engine = runtime.companion().triggers();
        int left = width / 2 - WIDTH / 2;
        String world = server == null ? "" : server.getWorldData().getLevelName();
        List<Trigger> all = engine.store().forWorld(world);
        total = all.size();
        page = Math.min(page, Math.max(0, (total - 1) / PAGE));
        shown = all.subList(Math.min(page * PAGE, total), Math.min(page * PAGE + PAGE, total));
        for (int index = 0; index < shown.size(); index++) {
            Trigger trigger = shown.get(index);
            int y = TOP + ROW * index;
            if (trigger.command() && trigger.when().phrases().stream().noneMatch(Phrases::open)) {
                button("testmcp.panel.run", left + WIDTH - 104, y, 50, () -> server.execute(() ->
                        runtime.companion().routine(server, trigger, Phrases.Slots.NONE)));
            }
            button("testmcp.panel.delete", left + WIDTH - 50, y, 50, () -> {
                server.execute(() -> engine.forget(trigger.name(), runtime.companion().player()));
                engine.store().remove(world, trigger.name());
                rebuildWidgets();
            });
        }
        int bottom = TOP + ROW * PAGE + 4;
        addRenderableWidget(Button.builder(Component.translatable("testmcp.panel.instincts",
                Component.translatable(engine.instincts().enabled() ? "testmcp.state.on" : "testmcp.state.off")),
                pressed -> {
                    try {
                        engine.instincts().enable(!engine.instincts().enabled());
                    } catch (IOException exception) {
                        pressed.setMessage(Component.literal(String.valueOf(exception.getMessage())));
                        return;
                    }
                    rebuildWidgets();
                }).bounds(left, bottom, WIDTH, 20).build());
        button("testmcp.panel.next", left, bottom + ROW, WIDTH / 2 - 2, () -> {
            page = (page + 1) * PAGE < total ? page + 1 : 0;
            rebuildWidgets();
        });
        button("gui.done", left + WIDTH / 2 + 2, bottom + ROW, WIDTH / 2 - 2, this::onClose);
    }

    private void button(String key, int x, int y, int buttonWidth, Runnable action) {
        addRenderableWidget(Button.builder(Component.translatable(key), pressed -> action.run())
                .bounds(x, y, buttonWidth, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, 16, 0xFFFFFFFF);
        graphics.centeredText(font, Component.translatable("testmcp.panel.saved", runtime.savedTokens()),
                width / 2, 28, 0xFFAAAAAA);
        for (int index = 0; index < shown.size(); index++) {
            Trigger trigger = shown.get(index);
            String label = trigger.command() ? trigger.when().phrases().getFirst() : trigger.name();
            graphics.text(font, font.plainSubstrByWidth(label, WIDTH - 110), width / 2 - WIDTH / 2,
                    TOP + ROW * index + 6, 0xFFFFFFFF);
        }
    }
}
