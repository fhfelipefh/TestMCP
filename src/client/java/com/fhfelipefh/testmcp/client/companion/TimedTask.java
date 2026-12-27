package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;

public class TimedTask implements Task {

    private static final int TICKS_PER_SECOND = 20;

    private final Task task;
    private final int seconds;
    private int ticks;

    public TimedTask(Task task, int seconds) {
        this.task = task;
        this.seconds = seconds;
    }

    @Override
    public String describe() {
        return task.describe();
    }

    @Override
    public void resume() {
        task.resume();
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (++ticks > seconds * TICKS_PER_SECOND) {
            Walker.halt(player);
            return ToolResult.ok(seconds + " seconds");
        }
        return task.tick(player);
    }
}
