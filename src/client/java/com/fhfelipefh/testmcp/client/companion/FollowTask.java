package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Supplier;

public class FollowTask implements Task {

    private static final int REPATH_TICKS = 20;
    private static final double CLOSE = 3.0;

    private final Supplier<ServerPlayer> leader;
    private Walker walker;
    private int ticks;

    public FollowTask(Supplier<ServerPlayer> leader) {
        this.leader = leader;
    }

    @Override
    public String describe() {
        return "following the player";
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        ServerPlayer target = leader.get();
        if (target == null || target.level() != player.level()) {
            return ToolResult.fail("The player is not in this dimension");
        }
        if (player.distanceTo(target) <= CLOSE) {
            Walker.halt(player);
            walker = null;
            return null;
        }
        if (walker == null || ticks++ % REPATH_TICKS == 0) {
            Cell aim = new Cell(target.getBlockX(), target.getBlockY(), target.getBlockZ());
            walker = new Walker(cell -> cell.distance(aim) <= CLOSE - 1, aim);
        }
        walker.tick(player);
        return null;
    }
}
