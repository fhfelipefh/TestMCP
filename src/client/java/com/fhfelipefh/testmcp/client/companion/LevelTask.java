package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class LevelTask implements Task {

    private static final double REACH = 4.3;
    private static final int ABOVE = 3;
    private static final double DROPS = 4.0;
    private static final double GATHER = 10.0;
    private static final int PATIENCE = 200;
    private static final int BELOW = 3;
    private static final List<String> FILL = List.of("dirt", "coarse_dirt", "cobblestone");

    private final BlockPos from;
    private final BlockPos to;
    private Deque<BlockPos> clear;
    private Deque<BlockPos> fill;
    private Walker walker;
    private BreakTask breaking;
    private Pickup pickup;
    private int cleared;
    private int filled;
    private int skipped;
    private int stalled;
    private boolean gathered;

    public LevelTask(BlockPos from, BlockPos to) {
        this.from = from;
        this.to = to;
    }

    @Override
    public String describe() {
        return "levelling, cleared " + cleared + ", filled " + filled;
    }

    @Override
    public void resume() {
        walker = null;
        if (breaking != null) {
            breaking.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (clear == null) {
            survey(player);
        }
        if (breaking != null) {
            ToolResult broken = breaking.tick(player);
            if (broken != null) {
                if (broken.error()) {
                    skipped++;
                } else {
                    cleared++;
                    pickup = new Pickup(Vec3.atCenterOf(clear.peek()), DROPS);
                }
                breaking = null;
                clear.poll();
            }
            return null;
        }
        if (pickup != null) {
            if (pickup.tick(player)) {
                pickup = null;
            }
            return null;
        }
        BlockPos spot = clear.isEmpty() ? fill.peek() : clear.peek();
        if (spot == null) {
            String text = "Levelled, cleared " + cleared + ", filled " + filled
                    + (skipped > 0 ? ", left " + skipped : "");
            return ToolResult.ok(text);
        }
        BlockState state = player.level().getBlockState(spot);
        if (!clear.isEmpty() && state.isAir()) {
            clear.poll();
            return null;
        }
        if (clear.isEmpty() && !state.canBeReplaced()) {
            fill.poll();
            return null;
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(spot)) > REACH) {
            if (walker == null) {
                walker = BreakTask.reaching(spot);
            }
            Walker.State walking = walker.tick(player);
            if (walking == Walker.State.MOVING && ++stalled <= PATIENCE) {
                return null;
            }
            walker = null;
            if (walking != Walker.State.ARRIVED) {
                stalled = 0;
                skipped++;
                (clear.isEmpty() ? fill : clear).poll();
                return null;
            }
        }
        stalled = 0;
        Walker.halt(player);
        walker = null;
        if (!clear.isEmpty()) {
            breaking = new BreakTask(spot);
            return null;
        }
        Item material = material(player);
        if (material == null && !gathered) {
            gathered = true;
            pickup = new Pickup(player.position(), GATHER);
            return null;
        }
        if (material == null) {
            return ToolResult.fail("Bring dirt or cobblestone to fill " + fill.size() + " holes");
        }
        if (Interactions.use(player, spot.below(), material).error() || player.level().getBlockState(spot).canBeReplaced()) {
            skipped++;
        } else {
            filled++;
        }
        fill.poll();
        return null;
    }

    private static Item material(AiPlayer player) {
        return FILL.stream().map(Items::item).filter(item -> Items.count(player, item) > 0).findFirst().orElse(null);
    }

    private void survey(AiPlayer player) {
        clear = new ArrayDeque<>();
        fill = new ArrayDeque<>();
        for (int y = from.getY() + ABOVE; y >= from.getY(); y--) {
            for (int x = from.getX(); x <= to.getX(); x++) {
                for (int z = from.getZ(); z <= to.getZ(); z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!player.level().getBlockState(pos).isAir() && player.level().getBlockEntity(pos) == null) {
                        clear.add(pos);
                    }
                }
            }
        }
        for (int y = from.getY() - BELOW; y < from.getY(); y++) {
            for (int x = from.getX(); x <= to.getX(); x++) {
                for (int z = from.getZ(); z <= to.getZ(); z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (player.level().getBlockState(pos).canBeReplaced()) {
                        fill.add(pos);
                    }
                }
            }
        }
    }
}
