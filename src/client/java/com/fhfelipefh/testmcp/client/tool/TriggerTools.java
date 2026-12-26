package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.client.companion.TriggerEngine;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.security.Consent;
import com.fhfelipefh.testmcp.trigger.Trigger;
import com.fhfelipefh.testmcp.trigger.TriggerParser;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

public final class TriggerTools {

    private static final Gson GSON = new Gson();

    private TriggerTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        TriggerEngine engine = runtime.companion().triggers();
        Tools.inWorld(runtime, "ai_trigger_set", "Create or replace a reflex that your player runs by itself, without "
                + "you, in this world. when is {type, target? (entity id or hostile), radius?, value?, around? (self or owner)} with type " + TriggerParser.CONDITIONS
                + ". do is a list of {action, item?, count?, x?, y?, z?, message?} with action " + TriggerParser.ACTIONS
                + ". It pauses the current task and resumes it afterwards. Higher priority interrupts lower. Needs "
                + "ai_spawn to run. Check results later with ai_trigger_list",
                ToolSpec.schema("name!:string", "when!:object", "do!:array", "priority:integer",
                        "cooldown_seconds:integer"), true, Consent.COMPANION, (minecraft, arguments) -> {
                    Trigger trigger = TriggerParser.parse(arguments);
                    return CompanionTools.onServer(minecraft, server -> {
                        engine.forget(trigger.name(), runtime.companion().player());
                        engine.store().put(server.getWorldData().getLevelName(), trigger);
                        return ToolResult.ok("Trigger " + trigger.name() + " saved");
                    });
                });
        Tools.inWorld(runtime, "ai_trigger_list", "List the triggers of this world with how often they fired and the "
                + "last result", ToolSpec.schema(), false, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> {
                    JsonArray list = new JsonArray();
                    for (Trigger trigger : engine.store().forWorld(server.getWorldData().getLevelName())) {
                        JsonObject entry = GSON.toJsonTree(trigger).getAsJsonObject();
                        TriggerEngine.Stats stats = engine.stats(trigger.name());
                        entry.addProperty("fired", stats.fired());
                        entry.addProperty("failed", stats.failed());
                        entry.addProperty("lastResult", stats.last());
                        list.add(entry);
                    }
                    JsonObject json = new JsonObject();
                    json.addProperty("running", engine.active());
                    json.add("triggers", list);
                    return ToolResult.json(json);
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
