package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;

public interface Task {

    String describe();

    ToolResult tick(AiPlayer player);

    default void resume() {
    }
}
