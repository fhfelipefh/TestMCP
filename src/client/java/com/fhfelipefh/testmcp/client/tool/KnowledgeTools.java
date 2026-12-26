package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.client.companion.Items;
import com.fhfelipefh.testmcp.client.companion.Recipes;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.security.Consent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public final class KnowledgeTools {

    private static final int SEARCH_LIMIT = 60;

    private KnowledgeTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        Tools.add(runtime, "list_mods", "List the installed mods with their ids and descriptions", ToolSpec.schema(),
                false, Consent.NONE, (minecraft, arguments) -> Tools.done(mods()));
        Tools.add(runtime, "learn_mod", "Everything a mod adds: blocks, items with names, entities and recipe ids. "
                + "Follow with item_info to learn how each item works, and remember what you learn",
                ToolSpec.schema("mod!:string"), false, Consent.NONE,
                (minecraft, arguments) -> learn(minecraft, Tools.text(arguments, "mod")));
        Tools.add(runtime, "search_items", "Find item ids by part of the id or of the translated name",
                ToolSpec.schema("query!:string"), false, Consent.NONE,
                (minecraft, arguments) -> Tools.done(search(Tools.text(arguments, "query"))));
        Tools.inWorld(runtime, "item_info", "Name, tooltip text, recipes that make the item and recipes that use it",
                ToolSpec.schema("item!:string"), false, Consent.NONE,
                (minecraft, arguments) -> info(minecraft, Items.item(Tools.text(arguments, "item"))));
    }

    private static ToolResult mods() {
        JsonArray list = new JsonArray();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            if (mod.getContainingMod().isPresent() || mod.getMetadata().getId().startsWith("fabric")) {
                continue;
            }
            JsonObject entry = new JsonObject();
            entry.addProperty("id", mod.getMetadata().getId());
            entry.addProperty("name", mod.getMetadata().getName());
            entry.addProperty("description", mod.getMetadata().getDescription());
            list.add(entry);
        }
        JsonObject json = new JsonObject();
        json.add("mods", list);
        return ToolResult.json(json);
    }

    private static CompletableFuture<ToolResult> learn(Minecraft minecraft, String namespace) {
        JsonObject json = new JsonObject();
        JsonObject items = new JsonObject();
        BuiltInRegistries.ITEM.keySet().stream().filter(key -> key.getNamespace().equals(namespace)).sorted()
                .forEach(key -> items.addProperty(key.toString(), name(BuiltInRegistries.ITEM.getValue(key))));
        JsonArray blocks = new JsonArray();
        BuiltInRegistries.BLOCK.keySet().stream().filter(key -> key.getNamespace().equals(namespace)).sorted()
                .forEach(key -> blocks.add(key.toString()));
        JsonArray entities = new JsonArray();
        BuiltInRegistries.ENTITY_TYPE.keySet().stream().filter(key -> key.getNamespace().equals(namespace)).sorted()
                .forEach(key -> entities.add(key.toString()));
        json.add("items", items);
        json.add("blocks", blocks);
        json.add("entities", entities);
        if (minecraft.getSingleplayerServer() == null) {
            return Tools.done(ToolResult.json(json));
        }
        return CompanionTools.onServer(minecraft, server -> {
            JsonArray recipes = new JsonArray();
            Recipes.crafting(server).stream().filter(recipe -> recipe.id().startsWith(namespace + ":"))
                    .forEach(recipe -> recipes.add(recipe.id()));
            json.add("craftingRecipes", recipes);
            return ToolResult.json(json);
        });
    }

    private static ToolResult search(String query) {
        String wanted = query.toLowerCase(Locale.ROOT);
        JsonObject found = new JsonObject();
        BuiltInRegistries.ITEM.keySet().stream().sorted()
                .filter(key -> key.toString().contains(wanted)
                        || name(BuiltInRegistries.ITEM.getValue(key)).toLowerCase(Locale.ROOT).contains(wanted))
                .limit(SEARCH_LIMIT)
                .forEach(key -> found.addProperty(key.toString(), name(BuiltInRegistries.ITEM.getValue(key))));
        return ToolResult.json(found);
    }

    private static String name(Item item) {
        return new ItemStack(item).getHoverName().getString();
    }

    private static CompletableFuture<ToolResult> info(Minecraft minecraft, Item item) {
        ItemStack stack = new ItemStack(item);
        JsonObject json = new JsonObject();
        json.addProperty("id", Items.id(item));
        json.addProperty("name", name(item));
        JsonArray tooltip = new JsonArray();
        stack.getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL)
                .forEach(line -> tooltip.add(line.getString()));
        json.add("tooltip", tooltip);
        if (minecraft.getSingleplayerServer() == null) {
            return Tools.done(ToolResult.json(json));
        }
        return CompanionTools.onServer(minecraft, server -> {
            JsonArray made = new JsonArray();
            JsonArray used = new JsonArray();
            for (Recipes.Recipe recipe : Recipes.crafting(server)) {
                ItemStack result = recipe.sample();
                if (result.getItem() == item) {
                    JsonObject entry = new JsonObject();
                    entry.addProperty("yields", result.getCount());
                    entry.addProperty("needsTable", recipe.needsTable());
                    entry.add("ingredients", ingredients(recipe));
                    made.add(entry);
                }
                if (recipe.slots().stream().flatMap(Optional::stream)
                        .anyMatch(ingredient -> ingredient.test(stack)) && !result.isEmpty()) {
                    used.add(Items.id(result.getItem()));
                }
            }
            json.add("recipes", made);
            json.add("usedIn", used);
            return ToolResult.json(json);
        });
    }

    private static JsonObject ingredients(Recipes.Recipe recipe) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Optional<Ingredient> slot : recipe.slots()) {
            slot.ifPresent(ingredient -> counts.merge(ingredient.items().limit(4)
                    .map(holder -> Items.id(holder.value())).reduce((a, b) -> a + " or " + b).orElse("unknown"), 1,
                    Integer::sum));
        }
        JsonObject json = new JsonObject();
        counts.forEach(json::addProperty);
        return json;
    }
}
