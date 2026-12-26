package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;

public class GotoTask implements Task {

    private final Cell target;
    private Walker walker;

    public GotoTask(Cell target) {
        this.target = target;
        resume();
    }

    @Override
    public void resume() {
        walker = new Walker(cell -> cell.x() == target.x() && cell.z() == target.z()
                && Math.abs(cell.y() - target.y()) <= 1, target);
    }

    @Override
    public String describe() {
        return "walking to " + target.x() + " " + target.y() + " " + target.z();
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        return switch (walker.tick(player)) {
            case MOVING -> null;
            case ARRIVED -> ToolResult.ok("Arrived at " + Walker.cell(player));
            case FAILED -> ToolResult.fail("No path, stopped at " + Walker.cell(player));
        };
    }
}
