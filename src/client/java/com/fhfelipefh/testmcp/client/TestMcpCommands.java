package com.fhfelipefh.testmcp.client;

import com.fhfelipefh.testmcp.client.companion.Instincts;
import com.fhfelipefh.testmcp.trigger.Schedule;
import net.minecraft.server.level.ServerPlayer;
import com.fhfelipefh.testmcp.client.companion.Companion;
import com.fhfelipefh.testmcp.client.companion.Items;
import java.util.regex.Pattern;
import java.util.regex.Matcher;
import java.util.List;
import com.fhfelipefh.testmcp.client.gui.RoutinesScreen;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import java.util.Set;
import com.google.gson.JsonObject;
import com.fhfelipefh.testmcp.trigger.TriggerParser;
import com.fhfelipefh.testmcp.trigger.Trigger;
import com.fhfelipefh.testmcp.trigger.Phrases;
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
                    context.getSource().sendFeedback(request(runtime,
                            StringArgumentType.getString(context, "request")));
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
                        .then(literal("instincts")
                                .then(literal("on").executes(context -> instincts(runtime, context.getSource(), true)))
                                .then(literal("off").executes(context -> instincts(runtime, context.getSource(), false)))
                                .then(literal("list").executes(context -> listInstincts(runtime, context.getSource())))
                                .then(argument("instinct", StringArgumentType.word())
                                        .suggests((context, builder) -> {
                                            Instincts.NAMES.forEach(builder::suggest);
                                            return builder.buildFuture();
                                        })
                                        .then(literal("on").executes(context -> choose(runtime, context.getSource(),
                                                StringArgumentType.getString(context, "instinct"), true)))
                                        .then(literal("off").executes(context -> choose(runtime, context.getSource(),
                                                StringArgumentType.getString(context, "instinct"), false)))))
                        .then(literal("place").then(argument("name", StringArgumentType.greedyString())
                                .executes(context -> {
                                    String name = StringArgumentType.getString(context, "name");
                                    Minecraft minecraft = Minecraft.getInstance();
                                    BlockPos spot = minecraft.hitResult instanceof BlockHitResult hit
                                            && hit.getType() == HitResult.Type.BLOCK
                                            ? hit.getBlockPos() : minecraft.player.blockPosition();
                                    onTriggers((triggers, world, player) -> triggers.places().put(world, name,
                                            new PlaceStore.Place(spot.getX(), spot.getY(), spot.getZ())), runtime);
                                    context.getSource().sendFeedback(Component.translatable("testmcp.place.saved",
                                            name, spot.toShortString()));
                                    return 1;
                                })))
                        .then(literal("places").executes(context -> {
                            onTriggers((triggers, world, player) -> triggers.places().forWorld(world)
                                    .forEach((name, place) -> context.getSource().sendFeedback(Component.literal(
                                            name + " | " + place.x() + ", " + place.y() + ", " + place.z()))), runtime);
                            return 1;
                        }))
                        .then(literal("panel").executes(context -> {
                            Minecraft minecraft = Minecraft.getInstance();
                            minecraft.schedule(() -> minecraft.gui.setScreen(new RoutinesScreen(runtime)));
                            return 1;
                        }))
                        .then(literal("tokens").executes(context -> {
                            context.getSource().sendFeedback(Component.translatable("testmcp.tokens",
                                    runtime.session().tokens(), runtime.session().calls(),
                                    runtime.companion().triggers().localRuns(), runtime.savedTokens()));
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
                        .then(literal("export").then(argument("file", StringArgumentType.word()).executes(context -> {
                            String file = StringArgumentType.getString(context, "file");
                            share(runtime, context.getSource(), (triggers, world, player) ->
                                    triggers.export(world, runtime.routineFiles(), file, ""));
                            return 1;
                        })))
                        .then(literal("import").then(argument("file", StringArgumentType.word()).executes(context -> {
                            String file = StringArgumentType.getString(context, "file");
                            share(runtime, context.getSource(), (triggers, world, player) ->
                                    triggers.load(world, runtime.routineFiles(), file, player));
                            return 1;
                        })))
                        .then(literal("scenarios").executes(context -> {
                            context.getSource().sendFeedback(Component.literal(
                                    String.join(", ", runtime.scenarios().library().ids())));
                            return 1;
                        }))
                        .then(literal("recipetests").then(argument("mod", StringArgumentType.word())
                                .executes(context -> {
                                    String mod = StringArgumentType.getString(context, "mod");
                                    onTriggers((triggers, world, player) -> {
                                        try {
                                            context.getSource().sendFeedback(Component.translatable(
                                                    "testmcp.recipes.generated", runtime.scenarios().generateRecipes(
                                                            Minecraft.getInstance().getSingleplayerServer(), mod)));
                                        } catch (IllegalArgumentException exception) {
                                            context.getSource().sendError(Component.literal(exception.getMessage()));
                                        }
                                    }, runtime);
                                    return 1;
                                })))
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

    private static int choose(TestMcpRuntime runtime, FabricClientCommandSource source, String name,
                              boolean enabled) {
        try {
            runtime.companion().triggers().instincts().choose(name, enabled);
            source.sendFeedback(Component.translatable(enabled ? "testmcp.instinct.on" : "testmcp.instinct.off",
                    name));
        } catch (IOException exception) {
            source.sendError(Component.literal(exception.getMessage()));
        }
        return 1;
    }

    private static int listInstincts(TestMcpRuntime runtime, FabricClientCommandSource source) {
        Set<String> off = runtime.companion().triggers().instincts().disabled();
        Instincts.NAMES.forEach(name -> source.sendFeedback(Component.translatable(
                off.contains(name) ? "testmcp.instinct.off" : "testmcp.instinct.on", name)));
        return 1;
    }

    private static int instincts(TestMcpRuntime runtime, FabricClientCommandSource source, boolean enabled) {
        try {
            runtime.companion().triggers().instincts().enable(enabled);
            source.sendFeedback(Component.translatable(enabled ? "testmcp.instincts.on" : "testmcp.instincts.off"));
        } catch (IOException exception) {
            source.sendError(Component.literal(exception.getMessage()));
        }
        return 1;
    }

    private interface Sharing {
        String apply(TriggerEngine triggers, String world, AiPlayer player);
    }

    private static void share(TestMcpRuntime runtime, FabricClientCommandSource source, Sharing sharing) {
        onTriggers((triggers, world, player) -> {
            try {
                source.sendFeedback(Component.literal("[TestMCP] " + sharing.apply(triggers, world, player)));
            } catch (IllegalArgumentException | IllegalStateException exception) {
                source.sendError(Component.literal(exception.getMessage()));
            }
        }, runtime);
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

    private static final Set<String> SAVE = Set.of("salvar", "save", "guardar");
    private static final Set<String> YES = Set.of("sim", "yes", "si");
    private static final Set<String> NO = Set.of("nao", "no");
    private static final Pattern WHERE = Pattern.compile(
            "(?:onde tem|onde esta|onde estao|where is|where are|donde hay|donde esta) (.+)");
    private static final Pattern LEARN = Pattern.compile("(?:aprender|aprenda|aprende|learn) (.+)");
    private static final Set<String> READY = Set.of("pronto", "done", "listo");
    private static final Set<String> CANCEL = Set.of("cancelar", "cancel");
    private static final Set<String> GUARD = Set.of("vigie a base", "vigiar a base", "vigia a base",
            "guard the base", "vigila la base");
    private static final Set<String> STOP = Set.of("pare", "parar", "stop", "para");
    private static final Set<String> STORE = Set.of("guarde tudo", "guarda tudo", "guardar tudo", "store everything",
            "store all", "guarda todo");
    private static final Pattern MAKE = Pattern.compile(
            "(?:fabrique|fabrica|craft|crafte|make|haz|fabricar) (?:(\\d{1,3}) )?(?:uma? |a |an |una? )?(.+)");
    private static TriggerStore.Match suggested;
    private static String suggestedRequest = "";

    private static Component request(TestMcpRuntime runtime, String text) {
        if (!runtime.control().granted(Consent.COMPANION)) {
            return Component.translatable("testmcp.companion.consent");
        }
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        boolean local = server != null && !runtime.control().paused() && !runtime.control().readOnly();
        String word = Phrases.normalize(text);
        TriggerStore.Match pending = suggested;
        suggested = null;
        if (local && SAVE.contains(word)) {
            return save(runtime, server);
        }
        if (local && pending != null && YES.contains(word)) {
            return start(runtime, server, pending);
        }
        if (pending != null && NO.contains(word)) {
            return forward(runtime, suggestedRequest);
        }
        Matcher lesson = LEARN.matcher(word);
        if (local && lesson.matches()) {
            server.execute(() -> runtime.teacher().begin(server, lesson.group(1)));
            return Component.translatable("testmcp.learn.started", lesson.group(1));
        }
        if (local && runtime.teacher().learning() && READY.contains(word)) {
            server.execute(() -> learned(runtime, server));
            return Component.translatable("testmcp.learn.saving");
        }
        if (runtime.teacher().learning() && CANCEL.contains(word)) {
            runtime.teacher().cancel();
            return Component.translatable("testmcp.learn.cancelled");
        }
        Optional<Schedule.Request> timed = local ? Schedule.parse(word) : Optional.empty();
        if (timed.isPresent() && schedule(runtime, server, timed.get())) {
            return Component.translatable("testmcp.schedule.saved", timed.get().task());
        }
        Optional<Component> blueprint = local ? BlueprintCommands.handle(runtime, server, text)
                : Optional.empty();
        if (blueprint.isPresent()) {
            return blueprint.get();
        }
        Matcher asked = WHERE.matcher(word);
        if (local && asked.matches()) {
            List<String> found = runtime.chests().find(server.getWorldData().getLevelName(), asked.group(1));
            return found.isEmpty() ? Component.translatable("testmcp.memory.none", asked.group(1))
                    : Component.literal(String.join("; ", found));
        }
        Optional<TriggerStore.Match> match = local ? runtime.companion().triggers().store()
                .command(server.getWorldData().getLevelName(), text) : Optional.empty();
        if (match.isEmpty()) {
            if (local && GUARD.contains(word)) {
                server.execute(() -> runtime.companion().guard(server, 10));
                return Component.translatable("testmcp.routine.started");
            }
            if (local && STOP.contains(word)) {
                server.execute(() -> runtime.companion().cancel("Stopped by the owner"));
                return Component.translatable("testmcp.routine.stopped");
            }
            if (local && STORE.contains(word)) {
                server.execute(() -> runtime.companion().store(server));
                return Component.translatable("testmcp.routine.started");
            }
            Matcher order = MAKE.matcher(word);
            if (local && order.matches()) {
                try {
                    String item = Items.resolve(order.group(2));
                    int count = order.group(1) == null ? 1 : Integer.parseInt(order.group(1));
                    server.execute(() -> runtime.companion().make(server, item, count));
                    return Component.translatable("testmcp.routine.started");
                } catch (IllegalArgumentException exception) {
                    return forward(runtime, text);
                }
            }
            return forward(runtime, text);
        }
        if (match.get().exact()) {
            return start(runtime, server, match.get());
        }
        suggested = match.get();
        suggestedRequest = text;
        return Component.translatable("testmcp.routine.suggest", match.get().phrase());
    }

    private static boolean schedule(TestMcpRuntime runtime, IntegratedServer server, Schedule.Request request) {
        String world = server.getWorldData().getLevelName();
        TriggerStore store = runtime.companion().triggers().store();
        List<Trigger.Step> steps = STORE.contains(request.task())
                ? List.of(new Trigger.Step("store", "", 1, 0, 0, 0, "", false))
                : store.command(world, request.task()).filter(TriggerStore.Match::exact)
                .map(match -> match.trigger().actions()).orElse(List.of());
        if (steps.isEmpty()) {
            return false;
        }
        String name = (request.type() + "_" + request.value() + "_" + request.task()).replace(' ', '_')
                .replaceAll("[^a-z0-9_-]", "");
        store.put(world, new Trigger(name.substring(0, Math.min(name.length(), 32)),
                new Trigger.Condition(request.type(), "", 16, request.value(), "self"), steps, 0, 5));
        return true;
    }

    private static void learned(TestMcpRuntime runtime, IntegratedServer server) {
        Optional<JsonObject> seen = runtime.teacher().finish(server);
        ServerPlayer owner = Companion.owner(server);
        if (owner == null) {
            return;
        }
        if (seen.isEmpty()) {
            owner.sendSystemMessage(Component.translatable("testmcp.routine.nothing"));
            return;
        }
        try {
            Trigger routine = TriggerParser.parse(seen.get());
            runtime.companion().triggers().store().put(server.getWorldData().getLevelName(), routine);
            owner.sendSystemMessage(Component.translatable("testmcp.learn.saved",
                    routine.when().phrases().getFirst(), routine.actions().size()));
        } catch (IllegalArgumentException | IllegalStateException exception) {
            owner.sendSystemMessage(Component.literal(exception.getMessage()));
        }
    }

    private static Component start(TestMcpRuntime runtime, IntegratedServer server, TriggerStore.Match match) {
        server.execute(() -> runtime.companion().routine(server, match.trigger(), match.slots()));
        return Component.translatable("testmcp.routine.started");
    }

    private static Component forward(TestMcpRuntime runtime, String text) {
        return Component.translatable(runtime.requests().offer(text)
                ? "testmcp.companion.sent" : "testmcp.companion.queued");
    }

    private static Component save(TestMcpRuntime runtime, IntegratedServer server) {
        Optional<JsonObject> recorded = runtime.recorder().routine();
        if (recorded.isEmpty()) {
            return Component.translatable("testmcp.routine.nothing");
        }
        try {
            Trigger routine = TriggerParser.parse(recorded.get());
            runtime.companion().triggers().store().put(server.getWorldData().getLevelName(), routine);
            return Component.translatable("testmcp.routine.saved", routine.when().phrases().getFirst(),
                    routine.actions().size(), runtime.recorder().skipped());
        } catch (IllegalArgumentException | IllegalStateException exception) {
            return Component.literal(exception.getMessage());
        }
    }
}
