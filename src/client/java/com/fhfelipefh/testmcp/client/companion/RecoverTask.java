package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class RecoverTask implements Task {

    private static final double NEAR = 3.0;
    private static final double RADIUS = 8.0;

    private final BlockPos spot;
    private final Level level;
    private Walker walker;
    private Pickup pickup;
    private PortalTask portal;

    RecoverTask(BlockPos spot, Level level) {
        this.spot = spot;
        this.level = level;
    }

    @Override
    public void resume() {
        walker = null;
        if (portal != null) {
            portal.resume();
        }
    }

    @Override
    public String describe() {
        return "recovering items at " + spot.toShortString();
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (player.level() != level) {
            if (portal == null) {
                portal = new PortalTask();
            }
            ToolResult crossed = portal.tick(player);
            if (crossed == null) {
                return null;
            }
            if (crossed.error() || player.level() != level) {
                return ToolResult.fail("The items are in another dimension at " + spot.toShortString() + ". "
                        + crossed.text());
            }
            return null;
        }
        if (pickup != null) {
            return pickup.tick(player) ? ToolResult.ok("Recovered. Inventory: " + Items.contents(player)) : null;
        }
        if (walker == null) {
            Cell aim = new Cell(spot.getX(), spot.getY(), spot.getZ());
            walker = new Walker(cell -> cell.distance(aim) <= NEAR, aim);
        }
        return switch (walker.tick(player)) {
            case MOVING -> null;
            case ARRIVED -> {
                pickup = new Pickup(Vec3.atCenterOf(spot), RADIUS);
                yield null;
            }
            case FAILED -> ToolResult.fail("Cannot reach the place of death at " + spot.toShortString());
        };
    }
}
