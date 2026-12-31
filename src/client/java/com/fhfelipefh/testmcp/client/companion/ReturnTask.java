package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;

public class ReturnTask implements Task {

    private static final double FAR = 24;
    private static final double CLOSE = 12;
    private static final int TICKS = 6000;

    private final Cell home;
    private Walker walker;
    private int ticks;

    public ReturnTask(Cell home) {
        this.home = home;
    }

    public static boolean far(AiPlayer player, Cell home) {
        return Walker.cell(player).distance(home) > FAR;
    }

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public String describe() {
        return "going back to " + home.x() + " " + home.y() + " " + home.z();
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (walker == null) {
            walker = new Walker(cell -> cell.distance(home) <= CLOSE, home);
        }
        Walker.State state = walker.tick(player);
        if (state == Walker.State.ARRIVED) {
            return ToolResult.ok("Back at the work");
        }
        if (state == Walker.State.FAILED) {
            walker = null;
        }
        return ticks++ > TICKS ? ToolResult.fail("Could not get back to " + home) : null;
    }
}
