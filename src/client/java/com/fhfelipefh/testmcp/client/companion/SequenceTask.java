package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.StringJoiner;

public class SequenceTask implements Task {

    private final Deque<Task> tasks;
    private final StringJoiner notes = new StringJoiner(". ");
    private boolean failed;

    public SequenceTask(List<Task> tasks) {
        this.tasks = new ArrayDeque<>(tasks);
    }

    @Override
    public String describe() {
        return tasks.isEmpty() ? "finishing" : tasks.getFirst().describe();
    }

    @Override
    public void resume() {
        if (!tasks.isEmpty()) {
            tasks.getFirst().resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (!tasks.isEmpty()) {
            ToolResult result = tasks.getFirst().tick(player);
            if (result == null) {
                return null;
            }
            tasks.removeFirst();
            notes.add(result.text());
            failed |= result.error();
            if (!tasks.isEmpty()) {
                return null;
            }
        }
        return failed ? ToolResult.fail(notes.toString()) : ToolResult.ok(notes.toString());
    }
}
