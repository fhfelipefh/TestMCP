package com.fhfelipefh.testmcp.client;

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

    private BlueprintCommands() {
    }

    static Optional<Component> handle(TestMcpRuntime runtime, IntegratedServer server, String word) {
        Matcher materials = MATERIALS.matcher(word);
        if (materials.matches() && known(runtime, materials.group(1))) {
            server.execute(() -> report(runtime, server, materials.group(1)));
            return Optional.of(Component.translatable("testmcp.blueprint.reading", materials.group(1)));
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
