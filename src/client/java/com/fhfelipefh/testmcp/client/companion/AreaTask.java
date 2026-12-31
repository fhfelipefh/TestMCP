package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import net.minecraft.core.BlockPos;

public class AreaTask implements Task {

    private final int width;
    private final int depth;
    private LevelTask level;

    public AreaTask(int width, int depth) {
        this.width = width;
        this.depth = depth;
    }

    @Override
    public String describe() {
        return level == null ? "levelling" : level.describe();
    }

    @Override
    public void resume() {
        if (level != null) {
            level.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (level == null) {
            BlockPos from = player.blockPosition().offset(-(width / 2), 0, -(depth / 2));
            level = new LevelTask(from, from.offset(width - 1, 0, depth - 1));
        }
        return level.tick(player);
    }
}
