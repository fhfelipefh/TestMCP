package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.NoteMarkers;
import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.memory.NoteStore;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.security.CommandPolicy;
import com.fhfelipefh.testmcp.security.Consent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class ChatTools {

    private static final long OUTPUT_WAIT_MILLIS = 1000;

    private ChatTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        Tools.inWorld(runtime, "send_chat", "Send a chat message as the player",
                ToolSpec.schema("message!:string"), true, Consent.CHAT, (minecraft, arguments) -> {
                    String message = Tools.text(arguments, "message");
                    if (message.startsWith("/")) {
                        return Tools.fail("Use run_command for commands");
                    }
                    minecraft.getConnection().sendChat(message);
                    return Tools.ok("Sent");
                });
        Tools.inWorld(runtime, "run_command",
                "Run a command with the player's own permissions and return the game messages that follow",
                ToolSpec.schema("command!:string"), true, Consent.NONE,
                (minecraft, arguments) -> run(runtime, minecraft, Tools.text(arguments, "command")));
        Tools.add(runtime, "screenshot", "Capture the game view as a PNG", ToolSpec.schema(), false,
                Consent.SCREENSHOT, (minecraft, arguments) -> screenshot(runtime, minecraft));
        Tools.inWorld(runtime, "show_message", "Accessibility help: show a short message only to the local player",
                ToolSpec.schema("message!:string"), true, Consent.ASSIST, (minecraft, arguments) -> {
                    minecraft.player.sendOverlayMessage(Component.literal("[TestMCP] "
                            + Tools.text(arguments, "message")));
                    return Tools.ok("Shown");
                });
        Tools.inWorld(runtime, "remember", "Save a local TestMCP note about this world, marked in game where it was made",
                ToolSpec.schema("note!:string"), true, Consent.MEMORY, (minecraft, arguments) -> {
                    NoteStore.Note note = runtime.notes().add(NoteMarkers.worldId(minecraft),
                            NoteMarkers.dimensionId(minecraft), Tools.text(arguments, "note"),
                            minecraft.player.blockPosition().toShortString(), "agent");
                    return Tools.ok("Saved note " + note.id());
                });
        Tools.inWorld(runtime, "recall", "Read the TestMCP notes of this world from any past session",
                ToolSpec.schema(), false, Consent.MEMORY, (minecraft, arguments) -> {
                    JsonArray list = new JsonArray();
                    runtime.notes().forWorld(NoteMarkers.worldId(minecraft)).forEach(note -> {
                        JsonObject entry = new JsonObject();
                        entry.addProperty("id", note.id());
                        entry.addProperty("note", note.text());
                        entry.addProperty("position", note.position());
                        entry.addProperty("dimension", note.dimension());
                        entry.addProperty("createdAt", note.createdAt());
                        entry.addProperty("author", note.author());
                        list.add(entry);
                    });
                    JsonObject json = new JsonObject();
                    json.add("notes", list);
                    return Tools.ok(json.toString());
                });
        Tools.inWorld(runtime, "forget", "Delete one TestMCP note of this world by id",
                ToolSpec.schema("id!:string"), true, Consent.MEMORY, (minecraft, arguments) ->
                        runtime.notes().remove(NoteMarkers.worldId(minecraft), Tools.text(arguments, "id"))
                                ? Tools.ok("Deleted") : Tools.fail("No note with that id"));
    }

    public static CompletableFuture<ToolResult> run(TestMcpRuntime runtime, Minecraft minecraft, String raw) {
        String command = CommandPolicy.normalize(raw);
        if (CommandPolicy.isForbidden(command)) {
            return Tools.fail("TestMCP never changes operators or its own settings through commands");
        }
        if (CommandPolicy.isChat(command) && !runtime.control().granted(Consent.CHAT)) {
            return Tools.fail("Messaging commands need the CHAT consent");
        }
        long before = runtime.events().lastSequence();
        minecraft.getConnection().sendCommand(command);
        return CompletableFuture.supplyAsync(() -> outcome(runtime, before),
                CompletableFuture.delayedExecutor(OUTPUT_WAIT_MILLIS, TimeUnit.MILLISECONDS));
    }

    private static ToolResult outcome(TestMcpRuntime runtime, long before) {
        JsonObject json = new JsonObject();
        json.addProperty("sent", true);
        json.add("output", runtime.events().commandOutput(before, runtime.control().granted(Consent.CHAT)));
        return runtime.events().any("command_error", before) ? ToolResult.fail(json.toString()) : ToolResult.json(json);
    }

    private static CompletableFuture<ToolResult> screenshot(TestMcpRuntime runtime, Minecraft minecraft) {
        Path file = runtime.dataDirectory().resolve("last-screenshot.png");
        return capture(minecraft, file).thenApply(success -> {
            if (!success) {
                return ToolResult.fail("Screenshot failed");
            }
            try {
                return ToolResult.image("Screenshot", Base64.getEncoder().encodeToString(Files.readAllBytes(file)));
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        });
    }

    public static CompletableFuture<Boolean> capture(Minecraft minecraft, Path target) {
        CompletableFuture<Boolean> result = new CompletableFuture<>();
        Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                Files.createDirectories(target.getParent());
                image.writeToFile(target);
                result.complete(true);
            } catch (IOException exception) {
                result.complete(false);
            }
        });
        return result;
    }
}
