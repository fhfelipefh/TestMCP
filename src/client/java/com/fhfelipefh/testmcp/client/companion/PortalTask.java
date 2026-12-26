package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public class PortalTask implements Task {

    private static final int RADIUS = 64;
    private static final int HEIGHT = 24;
    private static final int TIMEOUT = 1200;

    private ResourceKey<Level> from;
    private Walker walker;
    private boolean leaving;
    private boolean entered;
    private int ticks;

    @Override
    public String describe() {
        return "going through the nearest nether portal";
    }

    @Override
    public void resume() {
        walker = null;
        entered = false;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (from == null) {
            from = player.level().dimension();
            leaving = inPortal(player, player.blockPosition());
        }
        if (player.level().dimension() != from) {
            Walker.halt(player);
            return ToolResult.ok("Now in " + player.level().dimension().identifier() + " at "
                    + player.blockPosition().toShortString());
        }
        if (ticks++ > TIMEOUT) {
            return ToolResult.fail("The portal did not take me anywhere");
        }
        if (entered && inPortal(player, player.blockPosition())) {
            Walker.halt(player);
            return null;
        }
        if (walker == null) {
            walker = leaving ? away(player) : towards(player);
            if (walker == null) {
                return ToolResult.fail("No nether portal in loaded chunks within " + RADIUS + " blocks");
            }
        }
        Walker.State state = walker.tick(player);
        if (state == Walker.State.FAILED) {
            return ToolResult.fail("Cannot reach the portal");
        }
        if (state == Walker.State.ARRIVED) {
            entered = !leaving;
            leaving = false;
            walker = null;
        }
        return null;
    }

    private static boolean inPortal(AiPlayer player, BlockPos pos) {
        return player.level().getBlockState(pos).is(Blocks.NETHER_PORTAL);
    }

    private static Walker away(AiPlayer player) {
        BlockPos start = player.blockPosition();
        Cell aim = new Cell(start.getX() + 2, start.getY(), start.getZ() + 2);
        return new Walker(cell -> !inPortal(player, new BlockPos(cell.x(), cell.y(), cell.z()))
                && Math.hypot(cell.x() - start.getX(), cell.z() - start.getZ()) >= 1.5, aim);
    }

    private static Walker towards(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos found = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RADIUS, -HEIGHT, -RADIUS),
                origin.offset(RADIUS, HEIGHT, RADIUS))) {
            double distance = pos.distSqr(origin);
            if (distance < best && player.level().hasChunkAt(pos) && inPortal(player, pos)
                    && !inPortal(player, pos.below())) {
                best = distance;
                found = pos.immutable();
            }
        }
        if (found == null) {
            return null;
        }
        Cell aim = new Cell(found.getX(), found.getY(), found.getZ());
        return new Walker(cell -> cell.equals(aim), aim);
    }
}
