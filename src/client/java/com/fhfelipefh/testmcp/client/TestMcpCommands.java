package com.fhfelipefh.testmcp.client;

import com.fhfelipefh.testmcp.scenario.VisualComparison;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

final class TestMcpCommands {

    private TestMcpCommands() {
    }

    static void register(TestMcpRuntime runtime) {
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
}
