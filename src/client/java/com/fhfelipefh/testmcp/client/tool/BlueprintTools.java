package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.client.companion.Supplies;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.security.Consent;

import java.io.IOException;

public final class BlueprintTools {

    private BlueprintTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        Tools.inWorld(runtime, "ai_blueprint_list", "Blueprint files (.litematic, .schem, .nbt) in "
                + "config/testmcp/blueprints", ToolSpec.schema(), false, Consent.COMPANION,
                (minecraft, arguments) -> {
                    try {
                        return Tools.ok(String.join(", ", runtime.blueprints().names()));
                    } catch (IOException exception) {
                        return Tools.fail(exception.getMessage());
                    }
                });
        Tools.inWorld(runtime, "ai_blueprint_info", "Size, author, materials and what is missing for a blueprint",
                ToolSpec.schema("name!:string"), false, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> {
                    if (runtime.companion().player() == null) {
                        return ToolResult.fail("Call ai_spawn first");
                    }
                    return ToolResult.ok(Supplies.report(runtime.companion().player(), runtime.chestMemory(),
                            runtime.blueprints().load(Tools.text(arguments, "name"))));
                }));
    }
}
