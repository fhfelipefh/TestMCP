package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

public class SiftTask implements Task {

    private static final int SIFTS = 120;

    private final int goal;
    private final ChestMemory memory;
    private final PlaceStore places;
    private Task errand;
    private Pickup pickup;
    private BlockPos sifted;
    private int sifts;

    public SiftTask(int goal, ChestMemory memory, PlaceStore places) {
        this.goal = goal;
        this.memory = memory;
        this.places = places;
    }

    @Override
    public String describe() {
        return "sifting gravel for flint" + (errand == null ? "" : ", " + errand.describe());
    }

    @Override
    public void resume() {
        if (errand != null) {
            errand.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (errand != null) {
            ToolResult result = errand.tick(player);
            if (result == null) {
                return null;
            }
            boolean broke = errand instanceof BreakTask;
            errand = null;
            Walker.halt(player);
            if (result.error()) {
                return result;
            }
            if (broke) {
                pickup = new Pickup(Vec3.atCenterOf(sifted), 4);
            }
            return null;
        }
        if (pickup != null) {
            if (pickup.tick(player)) {
                pickup = null;
            }
            return null;
        }
        if (Items.count(player, Items.item("flint")) >= goal) {
            return ToolResult.ok("Got flint");
        }
        if (Items.count(player, Items.item("gravel")) == 0) {
            errand = new MakeTask("minecraft:gravel", 1, memory, places);
            return null;
        }
        if (sifts++ > SIFTS) {
            return ToolResult.fail("No flint came out of the gravel");
        }
        sifted = beside(player);
        if (sifted == null) {
            return ToolResult.fail("No room to dig gravel for flint");
        }
        Hands.useBlock(player, sifted.below(), Direction.UP, false, Items.item("gravel"));
        if (!player.level().getBlockState(sifted).is(Blocks.GRAVEL)) {
            return ToolResult.fail("Could not place the gravel");
        }
        errand = new BreakTask(sifted);
        return null;
    }

    private static BlockPos beside(AiPlayer player) {
        BlockPos here = player.blockPosition();
        return BlockPos.betweenClosedStream(here.offset(-2, -1, -2), here.offset(2, 1, 2)).map(BlockPos::immutable)
                .filter(pos -> player.level().getBlockState(pos).canBeReplaced()
                        && player.level().getBlockState(pos.below())
                        .isCollisionShapeFullBlock(player.level(), pos.below())
                        && !player.getBoundingBox().intersects(new AABB(pos)))
                .min(Comparator.comparingDouble(pos -> pos.distSqr(here))).orElse(null);
    }
}
