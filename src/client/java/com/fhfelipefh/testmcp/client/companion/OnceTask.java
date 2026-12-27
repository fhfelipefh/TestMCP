package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;

import java.util.function.Function;

public class OnceTask implements Task {

    private final Function<AiPlayer, ToolResult> once;
    private final Function<AiPlayer, Task> longer;
    private Task task;

    public OnceTask(Function<AiPlayer, ToolResult> once, Function<AiPlayer, Task> longer) {
        this.once = once;
        this.longer = longer;
    }

    @Override
    public String describe() {
        return task == null ? "using" : task.describe();
    }

    @Override
    public void resume() {
        if (task != null) {
            task.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (longer == null) {
            return once.apply(player);
        }
        if (task == null) {
            task = longer.apply(player);
        }
        return task.tick(player);
    }
}
