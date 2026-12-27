package com.fhfelipefh.testmcp.client.tool;

import java.util.List;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import com.fhfelipefh.testmcp.trigger.Phrases;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CompletableFuture;
import java.util.StringJoiner;
import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.client.companion.TriggerEngine;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.security.Consent;
import com.fhfelipefh.testmcp.trigger.Trigger;
import com.fhfelipefh.testmcp.trigger.TriggerParser;
import com.google.gson.Gson;

public final class TriggerTools {

    private static final Gson GSON = new Gson();

    private static final int RUN_WAIT_SECONDS = 45;

    private TriggerTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        TriggerEngine engine = runtime.companion().triggers();
        Tools.inWorld(runtime, "ai_trigger_set", "Save a reflex or routine that runs without you and costs no "
                + "tokens. when {type, target?, radius?, value?, around? self|owner, phrases?}, types "
                + TriggerParser.CONDITIONS + ". at_time runs daily at game hour value (6 is dawn), "
                + "every_minutes every value minutes. command runs when the owner types a phrase after /ia; {n} in a phrase "
                + "is a number, used by steps with count \"{n}\". do is a list of {action, item?, count?, x?, y?, z?, "
                + "message?, deliver?}, actions " + TriggerParser.ACTIONS + ". mine and collect take the block in item, "
                + "fill_bucket takes lava or water. Phrases may also use {item} and {place}, used by item \"{item}\" and "
                + "place \"{place}\". goto, deposit and take accept place instead of x y z. A step may have if (run only when) "
                + "and while (repeat while), each a state condition",
                ToolSpec.schema("name!:string", "when!:object", "do!:array", "priority:integer",
                        "cooldown_seconds:integer"), true, Consent.COMPANION, (minecraft, arguments) -> {
                    Trigger trigger = TriggerParser.parse(arguments);
                    return CompanionTools.onServer(minecraft, server -> {
                        engine.forget(trigger.name(), runtime.companion().player());
                        engine.store().put(server.getWorldData().getLevelName(), trigger);
                        return ToolResult.ok("Trigger " + trigger.name() + " saved");
                    });
                });
        Tools.inWorld(runtime, "ai_trigger_list", "One line per routine: name, condition, runs, failures, last "
                + "result. name returns its full definition", ToolSpec.schema("name:string"), false,
                Consent.COMPANION, (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> {
                    StringJoiner lines = new StringJoiner(System.lineSeparator());
                    lines.setEmptyValue("No routines");
                    for (Trigger trigger : engine.store().forWorld(server.getWorldData().getLevelName())) {
                        if (arguments.has("name")) {
                            if (trigger.name().equals(Tools.text(arguments, "name"))) {
                                return ToolResult.ok(GSON.toJson(trigger));
                            }
                            continue;
                        }
                        TriggerEngine.Stats stats = engine.stats(trigger.name());
                        lines.add(trigger.name() + " | " + trigger.when().type() + " | " + stats.fired() + " | "
                                + stats.failed() + " | " + stats.last());
                    }
                    return ToolResult.ok(lines.toString());
                }));
        Tools.inWorld(runtime, "ai_trigger_run", "Run a saved routine now with one call. number fills {n}",
                ToolSpec.schema("name!:string", "number:integer", "item:string", "place:string"), true, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> engine.store()
                        .forWorld(server.getWorldData().getLevelName()).stream()
                        .filter(trigger -> trigger.name().equals(Tools.text(arguments, "name"))).findFirst()
                        .map(trigger -> runtime.companion().routine(server, trigger,
                                new Phrases.Slots(Tools.integer(arguments, "number", 0),
                                        arguments.has("item") ? Tools.text(arguments, "item") : "",
                                        arguments.has("place") ? Phrases.normalize(Tools.text(arguments, "place"))
                                                : "")))
                        .orElseGet(() -> CompletableFuture.completedFuture(
                                ToolResult.fail("No routine with that name"))))
                        .thenCompose(future -> future.thenApply(result -> result).completeOnTimeout(
                                ToolResult.ok("Still running"), RUN_WAIT_SECONDS, TimeUnit.SECONDS)));
        Tools.inWorld(runtime, "ai_place_set", "Name a position of this world, such as home, mine or furnace, so "
                + "routines can use it", ToolSpec.schema("name!:string", "x!:integer", "y!:integer", "z!:integer"),
                true, Consent.COMPANION, (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> {
                    engine.places().put(server.getWorldData().getLevelName(), Tools.text(arguments, "name"),
                            new PlaceStore.Place(Tools.integer(arguments, "x", 0),
                                    Tools.integer(arguments, "y", 0), Tools.integer(arguments, "z", 0)));
                    return ToolResult.ok("Saved");
                }));
        Tools.inWorld(runtime, "ai_place_list", "Named positions of this world", ToolSpec.schema(), false,
                Consent.COMPANION, (minecraft, arguments) -> CompanionTools.onServer(minecraft, server ->
                        ToolResult.ok(GSON.toJson(engine.places().forWorld(server.getWorldData().getLevelName())))));
        Tools.inWorld(runtime, "ai_memory_find", "Where an item was last seen in chests opened by the owner or by "
                + "you", ToolSpec.schema("item!:string"), false, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> {
                    List<String> found = runtime.chests().find(server.getWorldData().getLevelName(),
                            Tools.text(arguments, "item"));
                    return ToolResult.ok(found.isEmpty() ? "Not seen in any chest" : String.join("; ", found));
                }));
        Tools.inWorld(runtime, "ai_trigger_export", "Write routines of this world to a shareable file in "
                + "config/testmcp/routines. name exports one routine, otherwise all",
                ToolSpec.schema("file!:string", "name:string"), true, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> ToolResult.ok("Exported to "
                        + engine.export(server.getWorldData().getLevelName(), runtime.routineFiles(),
                        Tools.text(arguments, "file"), arguments.has("name") ? Tools.text(arguments, "name") : ""))));
        Tools.inWorld(runtime, "ai_trigger_import", "Load the routines of a file in config/testmcp/routines into "
                + "this world. Same names are replaced", ToolSpec.schema("file!:string"), true, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> ToolResult.ok(
                        engine.load(server.getWorldData().getLevelName(), runtime.routineFiles(),
                                Tools.text(arguments, "file"), runtime.companion().player()))));
        Tools.inWorld(runtime, "ai_make", "Get an item however possible: inventory, chests, chopping, mining, "
                + "smelting and crafting what is missing. One call, no planning needed",
                ToolSpec.schema("item!:string", "count:integer"), true, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> runtime.companion()
                        .make(server, Tools.text(arguments, "item"), Tools.integer(arguments, "count", 1)))
                        .thenCompose(future -> future.completeOnTimeout(ToolResult.ok("Still running"),
                                RUN_WAIT_SECONDS, TimeUnit.SECONDS)));
        Tools.inWorld(runtime, "ai_store", "Put everything you carry except tools, armor and food into the chests "
                + "that already hold each item", ToolSpec.schema(), true, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> runtime.companion()
                        .store(server))
                        .thenCompose(future -> future.completeOnTimeout(ToolResult.ok("Still running"),
                                RUN_WAIT_SECONDS, TimeUnit.SECONDS)));
        Tools.inWorld(runtime, "ai_guard", "Patrol the named places of this world for some minutes, warn the owner "
                + "and fight hostile mobs. ai_stop ends it", ToolSpec.schema("minutes:integer"), true,
                Consent.COMPANION, (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> {
                    runtime.companion().guard(server, Tools.integer(arguments, "minutes", 10));
                    return ToolResult.ok("Guarding");
                }));
        Tools.inWorld(runtime, "ai_trigger_remove", "Delete a trigger of this world", ToolSpec.schema("name!:string"),
                true, Consent.COMPANION, (minecraft, arguments) -> {
                    String name = Tools.text(arguments, "name");
                    return CompanionTools.onServer(minecraft, server -> {
                        engine.forget(name, runtime.companion().player());
                        return engine.store().remove(server.getWorldData().getLevelName(), name)
                                ? ToolResult.ok("Removed") : ToolResult.fail("No trigger with that name");
                    });
                });
    }
}
