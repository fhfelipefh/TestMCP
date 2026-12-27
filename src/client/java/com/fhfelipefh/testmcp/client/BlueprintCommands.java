package com.fhfelipefh.testmcp.client;

import java.util.Set;
import com.fhfelipefh.testmcp.client.companion.Construction;
import com.fhfelipefh.testmcp.blueprint.Anchor;
import com.fhfelipefh.testmcp.client.companion.Supplies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class BlueprintCommands {

    private static final Pattern MATERIALS = Pattern.compile(
            "(?:materiais|materiales|materials)(?: (?:da|de|do|of|for))? (.+)");

    private static final Pattern BUILD = Pattern.compile("(?:(planifique|aplaine|aplane|nivele|nivela|level|flatten)"
            + "(?: (?:o solo|o terreno|o chao|the ground|el suelo|el terreno))?,? (?:e|and|y) )?"
            + "(?:construa|construir|constroi|construya|construye|build) (?:(?:isso|a|o|the|la|el) )?(.+)");
    private static final Pattern TURN = Pattern.compile(
            "(?:girad[oa]|rotated|rotado|turned) (90|180|270)(?: graus| degrees| grados)?");
    private static final Set<String> YES = Set.of("sim", "yes", "si");
    private static final Set<String> NO = Set.of("nao", "no");

    private BlueprintCommands() {
    }

    static Optional<Component> handle(TestMcpRuntime runtime, IntegratedServer server, String text) {
        String word = Anchor.plain(text);
        Construction construction = runtime.construction();
        if (construction.waiting() && YES.contains(word)) {
            server.execute(() -> say(construction.confirm()));
            return Optional.of(Component.translatable("testmcp.routine.started"));
        }
        if (construction.waiting() && NO.contains(word)) {
            construction.discard();
            return Optional.of(Component.translatable("testmcp.routine.stopped"));
        }
        Matcher build = BUILD.matcher(word);
        if (build.matches()) {
            return build(runtime, server, build.group(2), build.group(1) != null);
        }
        Matcher materials = MATERIALS.matcher(word);
        if (materials.matches() && known(runtime, materials.group(1))) {
            server.execute(() -> report(runtime, server, materials.group(1)));
            return Optional.of(Component.translatable("testmcp.blueprint.reading", materials.group(1)));
        }
        return Optional.empty();
    }

    private static Optional<Component> build(TestMcpRuntime runtime, IntegratedServer server, String rest,
                                             boolean level) {
        try {
            for (String file : runtime.blueprints().names()) {
                String name = Anchor.plain(file.substring(0, file.lastIndexOf('.')).replace('_', ' '));
                if (!rest.equals(name) && !rest.startsWith(name + " ") && !rest.equals(file.toLowerCase())) {
                    continue;
                }
                String after = rest.startsWith(name) ? rest.substring(name.length()) : "";
                Matcher turn = TURN.matcher(after);
                Integer quarters = turn.find() ? Integer.parseInt(turn.group(1)) / 90 : null;
                Anchor anchor = Anchor.parse(TURN.matcher(after).replaceAll("").strip());
                server.execute(() -> {
                    try {
                        say(runtime.construction().prepare(server, runtime.blueprints().load(file), anchor,
                                runtime.companion().triggers().places()
                                        .forWorld(server.getWorldData().getLevelName()), quarters, level));
                    } catch (RuntimeException exception) {
                        say(Component.literal(String.valueOf(exception.getMessage())));
                    }
                });
                return Optional.of(Component.translatable("testmcp.blueprint.reading", file));
            }
        } catch (IOException exception) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private static boolean known(TestMcpRuntime runtime, String name) {
        try {
            return runtime.blueprints().find(name).isPresent();
        } catch (IOException exception) {
            return false;
        }
    }

    static void say(Component message) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> {
            if (minecraft.player != null) {
                minecraft.player.sendSystemMessage(message);
            }
        });
    }

    private static void report(TestMcpRuntime runtime, IntegratedServer server, String name) {
        try {
            runtime.companion().spawn(server);
            say(Component.literal(Supplies.report(runtime.companion().player(), runtime.chestMemory(),
                    runtime.blueprints().load(name))));
        } catch (RuntimeException exception) {
            say(Component.literal(String.valueOf(exception.getMessage())));
        }
    }
}
