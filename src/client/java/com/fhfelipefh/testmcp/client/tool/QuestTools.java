package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.client.companion.Companion;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.security.Consent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class QuestTools {

    private static final Pattern QUEST = Pattern.compile(
            "^(?:quest|quests|mission|missions)\\.([a-z0-9_-]+)\\.([a-z0-9_./-]+)\\."
                    + "(title|name|task|objective|description|desc|note|hint)$");
    private static final int PAGE = 20;

    private QuestTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        Tools.inWorld(runtime, "ai_quests", "Read quests and goals. With mod, reads that mod's quest book texts in "
                + "order (title, task, hint, related item); without mod, lists the game advancements the owner has "
                + "not done yet. from skips entries already seen", ToolSpec.schema("mod:string", "from:integer"),
                false, Consent.NONE, (minecraft, arguments) -> {
                    int from = Math.max(0, Tools.integer(arguments, "from", 0));
                    if (arguments.has("mod")) {
                        return Tools.done(book(minecraft, Tools.text(arguments, "mod"), from));
                    }
                    return CompanionTools.onServer(minecraft, server -> advancements(server, from));
                });
    }

    private static ToolResult book(Minecraft minecraft, String mod, int from) {
        Map<String, JsonObject> quests = new LinkedHashMap<>();
        read(minecraft, mod, "en_us", quests);
        read(minecraft, mod, minecraft.options.languageCode, quests);
        if (quests.isEmpty()) {
            return ToolResult.fail("No quest texts found for " + mod + ". Try ai_quests without mod");
        }
        quests.forEach((id, quest) -> {
            Identifier item = Identifier.tryBuild(mod, id);
            if (item != null && BuiltInRegistries.ITEM.containsKey(item)) {
                quest.addProperty("item", item.toString());
            }
        });
        return page(quests.values().stream().toList(), from);
    }

    private static void read(Minecraft minecraft, String mod, String language, Map<String, JsonObject> quests) {
        Identifier file = Identifier.tryBuild(mod, "lang/" + language + ".json");
        if (file == null) {
            return;
        }
        for (Resource resource : minecraft.getResourceManager().getResourceStack(file)) {
            try (Reader reader = resource.openAsReader()) {
                JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(entry -> {
                    Matcher key = QUEST.matcher(entry.getKey());
                    if (key.matches()) {
                        JsonObject quest = quests.computeIfAbsent(key.group(2), id -> {
                            JsonObject created = new JsonObject();
                            created.addProperty("id", id);
                            return created;
                        });
                        quest.addProperty(key.group(3), entry.getValue().getAsString());
                    }
                });
            } catch (IOException | RuntimeException exception) {
                return;
            }
        }
    }

    private static ToolResult advancements(MinecraftServer server, int from) {
        ServerPlayer owner = Companion.owner(server);
        if (owner == null) {
            return ToolResult.fail("No owner in the world");
        }
        List<JsonObject> open = server.getAdvancements().getAllAdvancements().stream()
                .filter(holder -> holder.value().display().isPresent()
                        && !owner.getAdvancements().getOrStartProgress(holder).isDone())
                .sorted((first, second) -> first.id().compareTo(second.id()))
                .map(QuestTools::advancement)
                .toList();
        return page(open, from);
    }

    private static JsonObject advancement(AdvancementHolder holder) {
        DisplayInfo display = holder.value().display().orElseThrow();
        JsonObject entry = new JsonObject();
        entry.addProperty("id", holder.id().toString());
        entry.addProperty("title", display.title().getString());
        entry.addProperty("task", display.description().getString());
        holder.value().parent().ifPresent(parent -> entry.addProperty("after", parent.toString()));
        return entry;
    }

    private static ToolResult page(List<JsonObject> entries, int from) {
        JsonArray list = new JsonArray();
        entries.stream().skip(from).limit(PAGE).forEach(list::add);
        JsonObject json = new JsonObject();
        json.addProperty("total", entries.size());
        json.addProperty("from", from);
        json.add("quests", list);
        return ToolResult.json(json);
    }
}
