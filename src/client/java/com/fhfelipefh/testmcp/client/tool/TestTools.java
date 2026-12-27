package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.scenario.Fuzzer;
import com.fhfelipefh.testmcp.scenario.ScenarioParser;
import com.fhfelipefh.testmcp.scenario.VisualComparison;
import com.fhfelipefh.testmcp.security.Consent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

public final class TestTools {

    private static final Pattern RAW_KEY = Pattern.compile("^[a-z0-9_]+(\\.[a-z0-9_]+){2,}$");

    private TestTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        Tools.add(runtime, "list_scenarios", "Scenarios of the library and of config/testmcp/scenarios",
                ToolSpec.schema(), false, Consent.NONE, (minecraft, arguments) -> list(runtime));
        Tools.add(runtime, "run_scenario",
                "Run a scenario (id, or inline definition) in a new disposable flat world",
                ToolSpec.schema("id:string", "definition:object"), true, Consent.NONE,
                (minecraft, arguments) -> Tools.ok(arguments.has("definition")
                        ? runtime.scenarios().start(ScenarioParser.parse(arguments.get("definition").toString()))
                        : runtime.scenarios().startById(Tools.text(arguments, "id"))));
        Tools.inWorld(runtime, "generate_recipe_tests", "Write a scenario asserting every current recipe of a mod "
                + "(namespace), to catch recipe regressions later with run_scenario",
                ToolSpec.schema("namespace!:string"), true, Consent.NONE,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> ToolResult.ok("Scenario "
                        + runtime.scenarios().generateRecipes(server, Tools.text(arguments, "namespace")))));
        Tools.add(runtime, "get_scenario_status", "Progress and result of the current or last scenario",
                ToolSpec.schema(), false, Consent.NONE,
                (minecraft, arguments) -> Tools.done(ToolResult.json(runtime.scenarios().status())));
        Tools.add(runtime, "compare_runs", "Write a side by side screenshot page for two run ids",
                ToolSpec.schema("first!:string", "second!:string"), false, Consent.NONE,
                (minecraft, arguments) -> compare(runtime, arguments));
        Tools.add(runtime, "fuzz",
                "Seeded fuzzing of block, entity or gui, in a disposable world. namespace picks the mod",
                ToolSpec.schema("target!:string", "seed:integer", "iterations:integer", "namespace:string"), true,
                Consent.NONE, (minecraft, arguments) -> fuzz(runtime, arguments));
        Tools.add(runtime, "scan_localization",
                "Missing translation keys of a mod namespace and raw keys visible on the open screen",
                ToolSpec.schema("namespace!:string"), false, Consent.NONE,
                (minecraft, arguments) -> Tools.done(scan(minecraft, Tools.text(arguments, "namespace"))));
    }

    private static CompletableFuture<ToolResult> list(TestMcpRuntime runtime) {
        JsonArray array = new JsonArray();
        runtime.scenarios().library().all().values().forEach(scenario -> {
            JsonObject json = new JsonObject();
            json.addProperty("id", scenario.id());
            json.addProperty("description", scenario.description());
            json.addProperty("requiresMods", String.join(",", scenario.requiredMods()));
            array.add(json);
        });
        return Tools.done(ToolResult.json(array));
    }

    private static CompletableFuture<ToolResult> compare(TestMcpRuntime runtime, JsonObject arguments) {
        try {
            return Tools.ok(VisualComparison.write(runtime.scenarios().reports(),
                    Tools.text(arguments, "first"), Tools.text(arguments, "second")).toString());
        } catch (IOException exception) {
            return Tools.fail(exception.getMessage());
        }
    }

    private static CompletableFuture<ToolResult> fuzz(TestMcpRuntime runtime, JsonObject arguments) {
        String target = Tools.text(arguments, "target");
        String namespace = arguments.has("namespace") ? Tools.text(arguments, "namespace") : "minecraft";
        long seed = arguments.has("seed") ? arguments.get("seed").getAsLong() : System.currentTimeMillis();
        Set<Identifier> keys = switch (target) {
            case "block" -> BuiltInRegistries.BLOCK.keySet();
            case "entity" -> BuiltInRegistries.ENTITY_TYPE.keySet();
            default -> Set.of();
        };
        List<String> candidates = keys.stream().filter(key -> key.getNamespace().equals(namespace))
                .map(Identifier::toString).sorted().toList();
        String run = runtime.scenarios().start(Fuzzer.generate(target, seed,
                Tools.integer(arguments, "iterations", 50), candidates));
        return Tools.ok("Started " + run + " with seed " + seed);
    }

    private static ToolResult scan(Minecraft minecraft, String namespace) {
        Language language = Language.getInstance();
        Set<String> missing = new TreeSet<>();
        BuiltInRegistries.BLOCK.keySet().stream().filter(key -> key.getNamespace().equals(namespace))
                .map(key -> BuiltInRegistries.BLOCK.getValue(key).getDescriptionId())
                .filter(key -> !language.has(key)).forEach(missing::add);
        BuiltInRegistries.ITEM.keySet().stream().filter(key -> key.getNamespace().equals(namespace))
                .map(key -> BuiltInRegistries.ITEM.getValue(key).getDescriptionId())
                .filter(key -> !language.has(key)).forEach(missing::add);
        BuiltInRegistries.ENTITY_TYPE.keySet().stream().filter(key -> key.getNamespace().equals(namespace))
                .map(key -> BuiltInRegistries.ENTITY_TYPE.getValue(key).getDescriptionId())
                .filter(key -> !language.has(key)).forEach(missing::add);
        Set<String> english = languageKeys(minecraft, namespace, "en_us");
        Set<String> portuguese = languageKeys(minecraft, namespace, "pt_br");
        Set<String> spanish = languageKeys(minecraft, namespace, "es_es");
        JsonObject json = new JsonObject();
        json.add("missingInCurrentLanguage", array(missing));
        json.add("missingInPtBr", array(difference(english, portuguese)));
        json.add("missingInEnUs", array(difference(portuguese, english)));
        json.add("missingInEsEs", array(difference(english, spanish)));
        List<String> raw = new ArrayList<>();
        if (minecraft.gui.screen() != null) {
            if (RAW_KEY.matcher(minecraft.gui.screen().getTitle().getString()).matches()) {
                raw.add(minecraft.gui.screen().getTitle().getString());
            }
            for (GuiEventListener child : minecraft.gui.screen().children()) {
                if (child instanceof AbstractWidget widget
                        && RAW_KEY.matcher(widget.getMessage().getString()).matches()) {
                    raw.add(widget.getMessage().getString());
                }
            }
        }
        json.add("rawKeysOnScreen", array(raw));
        return ToolResult.json(json);
    }

    private static Set<String> languageKeys(Minecraft minecraft, String namespace, String code) {
        Set<String> keys = new TreeSet<>();
        Optional<Resource> resource = minecraft.getResourceManager()
                .getResource(Identifier.fromNamespaceAndPath(namespace, "lang/" + code + ".json"));
        if (resource.isPresent()) {
            try (Reader reader = resource.get().openAsReader()) {
                for (String key : JsonParser.parseReader(reader).getAsJsonObject().keySet()) {
                    keys.add(key);
                }
            } catch (IOException exception) {
                throw new IllegalStateException("Cannot read language file", exception);
            }
        }
        return keys;
    }

    private static Set<String> difference(Set<String> from, Set<String> other) {
        Set<String> result = new TreeSet<>(from);
        result.removeAll(other);
        return result;
    }

    private static JsonArray array(Iterable<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return array;
    }
}
