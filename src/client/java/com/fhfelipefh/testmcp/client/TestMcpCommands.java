package com.fhfelipefh.testmcp.client;

import java.util.Optional;
import com.fhfelipefh.testmcp.trigger.TriggerStore;
import com.fhfelipefh.testmcp.client.companion.AiPlayer;
import com.fhfelipefh.testmcp.client.companion.TriggerEngine;
import com.fhfelipefh.testmcp.memory.NoteStore;
import com.fhfelipefh.testmcp.scenario.VisualComparison;
import com.fhfelipefh.testmcp.security.Consent;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;

import java.io.IOException;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

final class TestMcpCommands {

    private TestMcpCommands() {
    }

    static void register(TestMcpRuntime runtime) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                literal("ia").then(argument("request", StringArgumentType.greedyString()).executes(context -> {
                    context.getSource().sendFeedback(Component.translatable(request(runtime,
                            StringArgumentType.getString(context, "request"))));
                    return 1;
                }))));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
                literal("testmcp")
                        .then(literal("setup").executes(context -> {
                            Minecraft.getInstance().execute(runtime::openSetup);
                            return 1;
                        }))
                        .then(literal("pause").executes(context -> {
                            runtime.togglePause();
                            return 1;
                        }))
                        .then(literal("note").then(argument("text", StringArgumentType.greedyString())
                                .executes(context -> {
                                    Minecraft minecraft = Minecraft.getInstance();
                                    NoteStore.Note note = runtime.notes().add(NoteMarkers.worldId(minecraft),
                                            NoteMarkers.dimensionId(minecraft),
                                            StringArgumentType.getString(context, "text"),
                                            minecraft.player.blockPosition().toShortString(), "player");
                                    context.getSource().sendFeedback(Component.translatable("testmcp.note.saved",
                                            note.id()));
                                    return 1;
                                })))
                        .then(literal("notes").executes(context -> {
                            runtime.notes().forWorld(NoteMarkers.worldId(Minecraft.getInstance())).forEach(note ->
                                    context.getSource().sendFeedback(Component.literal(
                                            String.join(" | ", note.id(), note.position(), note.text()))));
                            return 1;
                        }))
                        .then(literal("forget").then(argument("id", StringArgumentType.word()).executes(context -> {
                            boolean removed = runtime.notes().remove(NoteMarkers.worldId(Minecraft.getInstance()),
                                    StringArgumentType.getString(context, "id"));
                            context.getSource().sendFeedback(Component.translatable(
                                    removed ? "testmcp.note.removed" : "testmcp.note.missing"));
                            return 1;
                        })))
                        .then(literal("triggers").executes(context -> {
                            onTriggers((triggers, world, player) -> {
                                if (triggers.store().forWorld(world).isEmpty()) {
                                    context.getSource().sendFeedback(Component.translatable("testmcp.trigger.none"));
                                }
                                triggers.store().forWorld(world).forEach(trigger -> context.getSource().sendFeedback(
                                        Component.translatable("testmcp.trigger.line", trigger.name(),
                                                trigger.when().type(), trigger.when().target(),
                                                triggers.stats(trigger.name()).fired())));
                            }, runtime);
                            return 1;
                        }))
                        .then(literal("tokens").executes(context -> {
                            context.getSource().sendFeedback(Component.translatable("testmcp.tokens",
                                    runtime.session().tokens(), runtime.session().calls(),
                                    runtime.companion().triggers().localRuns()));
                            return 1;
                        }))
                        .then(literal("untrigger").then(argument("name", StringArgumentType.word()).executes(context -> {
                            String name = StringArgumentType.getString(context, "name");
                            onTriggers((triggers, world, player) -> {
                                triggers.forget(name, player);
                                context.getSource().sendFeedback(Component.translatable(
                                        triggers.store().remove(world, name)
                                                ? "testmcp.trigger.removed" : "testmcp.trigger.missing"));
                            }, runtime);
                            return 1;
                        })))
                        .then(literal("scenarios").executes(context -> {
                            context.getSource().sendFeedback(Component.literal(
                                    String.join(", ", runtime.scenarios().library().ids())));
                            return 1;
                        }))
                        .then(literal("run").then(argument("id", StringArgumentType.word()).executes(context -> {
                            String id = StringArgumentType.getString(context, "id");
                            Minecraft.getInstance().execute(() -> {
                                try {
                                    runtime.scenarios().startById(id);
                                } catch (IllegalArgumentException | IllegalStateException exception) {
                                    context.getSource().sendError(Component.literal(exception.getMessage()));
                                }
                            });
                            return 1;
                        })))
                        .then(literal("compare").then(argument("first", StringArgumentType.word())
                                .then(argument("second", StringArgumentType.word()).executes(context -> {
                                    try {
                                        context.getSource().sendFeedback(Component.literal(VisualComparison.write(
                                                runtime.scenarios().reports(),
                                                StringArgumentType.getString(context, "first"),
                                                StringArgumentType.getString(context, "second")).toString()));
                                    } catch (IOException | IllegalArgumentException exception) {
                                        context.getSource().sendError(Component.literal(exception.getMessage()));
                                    }
                                    return 1;
                                }))))));
    }

    private interface TriggerAction {
        void apply(TriggerEngine triggers, String world, AiPlayer player);
    }

    private static void onTriggers(TriggerAction action, TestMcpRuntime runtime) {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            server.execute(() -> action.apply(runtime.companion().triggers(), server.getWorldData().getLevelName(),
                    runtime.companion().player()));
        }
    }

    private static boolean routine(TestMcpRuntime runtime, String text) {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null || runtime.control().paused() || runtime.control().readOnly()) {
            return false;
        }
        Optional<TriggerStore.Match> match = runtime.companion().triggers().store()
                .command(server.getWorldData().getLevelName(), text);
        match.ifPresent(found -> server.execute(() -> runtime.companion()
                .routine(server, found.trigger(), found.number())));
        return match.isPresent();
    }

    private static String request(TestMcpRuntime runtime, String text) {
        if (!runtime.control().granted(Consent.COMPANION)) {
            return "testmcp.companion.consent";
        }
        if (routine(runtime, text)) {
            return "testmcp.routine.started";
        }
        if (runtime.requests().offer(text)) {
            return "testmcp.companion.sent";
        }
        return "testmcp.companion.queued";
    }
}
