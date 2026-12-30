package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public class LightTask implements Task {

    private static final int HEIGHT = 6;
    private static final double REACH = 5.2;
    private static final int SETTLE = 5;
    private static final int BATCH = 16;
    private static final int WALK_TICKS = 300;

    private final int radius;
    private final ChestMemory memory;
    private final PlaceStore places;
    private final Set<BlockPos> skipped = new HashSet<>();
    private BlockPos center;
    private BlockPos spot;
    private Walker walker;
    private Task making;
    private int wait;
    private int ticks;
    private int lit;

    public LightTask(int radius, ChestMemory memory, PlaceStore places) {
        this.radius = radius;
        this.memory = memory;
        this.places = places;
    }

    @Override
    public void resume() {
        walker = null;
        if (making != null) {
            making.resume();
        }
    }

    @Override
    public String describe() {
        return making != null ? making.describe() : "lighting up, " + lit + " torches placed";
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (center == null) {
            center = player.blockPosition();
        }
        if (wait > 0) {
            wait--;
            return null;
        }
        Item torch = Items.item("torch");
        if (making != null) {
            ToolResult made = making.tick(player);
            if (made == null) {
                return null;
            }
            making = null;
            if (made.error()) {
                return ToolResult.fail("Placed " + lit + " torches, then ran out. " + made.text());
            }
            return null;
        }
        if (spot == null) {
            spot = darkest(player).orElse(null);
            walker = null;
            ticks = 0;
            if (spot == null) {
                return ToolResult.ok("Lit " + radius + " blocks around " + center.toShortString() + " with " + lit
                        + " torches" + (skipped.isEmpty() ? "" : ", " + skipped.size() + " dark spots out of reach"));
            }
        }
        if (!player.gameMode.isCreative() && Items.count(player, torch) == 0) {
            making = new MakeTask("minecraft:torch", BATCH, memory, places);
            return null;
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(spot.below())) > REACH) {
            if (walker == null) {
                walker = BreakTask.reaching(spot.below());
            }
            if (walker.tick(player) == Walker.State.FAILED || ++ticks > WALK_TICKS) {
                skipped.add(spot);
                spot = null;
            }
            return null;
        }
        Walker.halt(player);
        Interactions.use(player, spot.below(), torch);
        if (player.level().getBlockState(spot).getLightEmission() > 0) {
            lit++;
            wait = SETTLE;
        } else {
            skipped.add(spot);
        }
        spot = null;
        return null;
    }

    private Optional<BlockPos> darkest(AiPlayer player) {
        return BlockPos.betweenClosedStream(center.offset(-radius, -HEIGHT, -radius),
                        center.offset(radius, HEIGHT, radius))
                .filter(pos -> dark(player, pos))
                .map(BlockPos::immutable)
                .filter(pos -> !skipped.contains(pos))
                .min(Comparator.comparingDouble(pos -> pos.distSqr(player.blockPosition())));
    }

    private static boolean dark(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        return state.isAir() && player.level().getBrightness(LightLayer.BLOCK, pos) == 0
                && player.level().getBlockState(pos.below()).isFaceSturdy(player.level(), pos.below(), Direction.UP);
    }
}
