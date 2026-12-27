package com.fhfelipefh.testmcp.client;

import net.minecraft.core.BlockPos;
import java.util.function.Supplier;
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

    private static final Set<String> CONTINUE = Set.of("continuar", "continue", "continua", "continuar obra",
            "continue a obra", "continua a obra", "resume", "continuar la obra");

    private static final Pattern CHECK = Pattern.compile(
            "(?:confira|conferir|confere|verifique|check|verify|revisa) (?:(?:a|o|the|la|el) )?(.+)");
    private static final Pattern EXPORT = Pattern.compile(
            "(?:exporte|exportar|exporta|export) ([A-Za-z0-9_-]{1,40}) (-?\\d+) (-?\\d+) (-?\\d+) (-?\\d+) (-?\\d+) (-?\\d+)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern CAPTURE = Pattern.compile("(?:gere|gera|crie|cria|faca|faz|copie|copia|make|create|"
            + "generate|genera|crea|copy) (?:(?:um|uma|a|an|un) )?(?:(?:schematic|esquema|projeto|blueprint|copia) "
            + "(?:da|de|do|of) )?(?:(?:a|o|the|la) )?(?:(?:minha|meu|my|mi) )?(?:casa|construcao|house|building|"
            + "construccion)(?:,? (?:e|and|y) (?:re)?(?:construa|construir|constroi|build|rebuild|construye|"
            + "reconstrua|reconstruya)(?: (?:uma |a )?(?:igual|identica|the same))?(.*))?");
    private static final String CAPTURED = "minha_casa";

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
        if (CONTINUE.contains(word)) {
            server.execute(() -> {
                try {
                    say(construction.resume(server, runtime.blueprints()));
                } catch (RuntimeException exception) {
                    say(Component.literal(String.valueOf(exception.getMessage())));
                }
            });
            return Optional.of(Component.translatable("testmcp.routine.started"));
        }
        Matcher export = EXPORT.matcher(text.strip());
        if (export.matches()) {
            int[] value = new int[6];
            for (int index = 0; index < 6; index++) {
                value[index] = Integer.parseInt(export.group(index + 2));
            }
            answer(server, () -> construction.export(server, runtime.blueprints(), export.group(1),
                    new BlockPos(value[0], value[1], value[2]), new BlockPos(value[3], value[4], value[5])));
            return Optional.of(Component.translatable("testmcp.routine.started"));
        }
        Matcher capture = CAPTURE.matcher(word);
        if (capture.matches()) {
            String where = capture.group(1) == null ? "" : capture.group(1).strip();
            server.execute(() -> {
                try {
                    say(Component.literal(construction.capture(server, runtime.blueprints(), CAPTURED)));
                    if (!where.isEmpty()) {
                        say(construction.prepare(server, runtime.blueprints().load(CAPTURED), Anchor.parse(where),
                                runtime.companion().triggers().places()
                                        .forWorld(server.getWorldData().getLevelName()), 0, false));
                    }
                } catch (RuntimeException exception) {
                    say(Component.literal(String.valueOf(exception.getMessage())));
                }
            });
            return Optional.of(Component.translatable("testmcp.blueprint.reading", CAPTURED));
        }
        Matcher check = CHECK.matcher(word);
        if (check.matches()) {
            Optional<Found> found = find(runtime, check.group(1));
            if (found.isPresent()) {
                Optional<Anchor> where = found.get().after().isBlank() ? Optional.empty()
                        : Optional.of(Anchor.parse(found.get().after().strip()));
                answer(server, () -> construction.check(server, runtime.blueprints(), found.get().file(), where,
                        runtime.companion().triggers().places().forWorld(server.getWorldData().getLevelName())));
                return Optional.of(Component.translatable("testmcp.blueprint.reading", found.get().file()));
            }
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

    private record Found(String file, String after) {
    }

    private static Optional<Found> find(TestMcpRuntime runtime, String rest) {
        try {
            for (String file : runtime.blueprints().names()) {
                String name = Anchor.plain(file.substring(0, file.lastIndexOf('.')).replace('_', ' '));
                if (rest.equals(file.toLowerCase())) {
                    return Optional.of(new Found(file, ""));
                }
                if (rest.equals(name) || rest.startsWith(name + " ")) {
                    return Optional.of(new Found(file, rest.substring(name.length())));
                }
            }
        } catch (IOException exception) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private static void answer(IntegratedServer server, Supplier<String> reply) {
        server.execute(() -> {
            try {
                say(Component.literal(reply.get()));
            } catch (RuntimeException exception) {
                say(Component.literal(String.valueOf(exception.getMessage())));
            }
        });
    }

    private static Optional<Component> build(TestMcpRuntime runtime, IntegratedServer server, String rest,
                                             boolean level) {
        return find(runtime, rest).map(found -> {
            Matcher turn = TURN.matcher(found.after());
            Integer quarters = turn.find() ? Integer.parseInt(turn.group(1)) / 90 : null;
            Anchor anchor = Anchor.parse(TURN.matcher(found.after()).replaceAll("").strip());
            server.execute(() -> {
                try {
                    say(runtime.construction().prepare(server, runtime.blueprints().load(found.file()), anchor,
                            runtime.companion().triggers().places()
                                    .forWorld(server.getWorldData().getLevelName()), quarters, level));
                } catch (RuntimeException exception) {
                    say(Component.literal(String.valueOf(exception.getMessage())));
                }
            });
            return Component.translatable("testmcp.blueprint.reading", found.file());
        });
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
