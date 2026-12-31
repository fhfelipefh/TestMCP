package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class PortalBuildTask implements Task {

    private static final int FRAME = 10;
    private static final int SEARCH = 10;
    private static final int SIFTS = 80;
    private static final int PATIENCE = 40;
    private static final String OBSIDIAN = "minecraft:obsidian";
    private static final List<String> FILLERS = List.of("minecraft:cobblestone", "minecraft:dirt",
            "minecraft:netherrack");

    private record Placement(BlockPos cell, BlockPos support, Direction face, boolean filler) {
    }

    private final ChestMemory memory;
    private final PlaceStore places;
    private final List<Placement> placements = new ArrayList<>();
    private Task errand;
    private Walker walker;
    private Pickup pickup;
    private BlockPos origin;
    private BlockPos stand;
    private BlockPos sifted;
    private int sifts;
    private int step;
    private int tries;

    public PortalBuildTask(ChestMemory memory, PlaceStore places) {
        this.memory = memory;
        this.places = places;
    }

    @Override
    public String describe() {
        return "building a nether portal" + (errand == null ? "" : ", " + errand.describe());
    }

    @Override
    public void resume() {
        walker = null;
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
            boolean breaking = errand instanceof BreakTask;
            errand = null;
            Walker.halt(player);
            if (result.error()) {
                return ToolResult.fail("Could not build the portal. " + result.text());
            }
            if (breaking && sifted != null) {
                pickup = new Pickup(Vec3.atCenterOf(sifted), 4);
                sifted = null;
            }
            return null;
        }
        if (pickup != null) {
            if (pickup.tick(player)) {
                pickup = null;
            }
            return null;
        }
        if (player.level().dimension() == Level.END) {
            return ToolResult.fail("Nether portals do not work in the End");
        }
        if (origin == null) {
            ToolResult missing = supplies(player);
            return missing != null ? missing.error() ? missing : null : choose(player);
        }
        return build(player);
    }

    private ToolResult supplies(AiPlayer player) {
        if (count(player, OBSIDIAN) < FRAME) {
            return make(OBSIDIAN, FRAME);
        }
        if (FILLERS.stream().noneMatch(filler -> count(player, filler) > 0)) {
            return make("minecraft:dirt", 1);
        }
        if (lighter(player) != null) {
            return null;
        }
        if (count(player, "minecraft:flint") == 0) {
            return sift(player);
        }
        return make("minecraft:flint_and_steel", 1);
    }

    private ToolResult sift(AiPlayer player) {
        if (count(player, "minecraft:gravel") == 0) {
            return make("minecraft:gravel", 1);
        }
        if (sifts++ > SIFTS) {
            return ToolResult.fail("No flint came out of the gravel");
        }
        BlockPos spot = beside(player);
        if (spot == null) {
            return ToolResult.fail("No room to dig gravel for flint");
        }
        Hands.useBlock(player, spot.below(), Direction.UP, false, Items.item("gravel"));
        if (!player.level().getBlockState(spot).is(Blocks.GRAVEL)) {
            return ToolResult.fail("Could not place the gravel");
        }
        sifted = spot;
        errand = new BreakTask(spot);
        return ToolResult.ok("sifting");
    }

    private static BlockPos beside(AiPlayer player) {
        BlockPos here = player.blockPosition();
        return BlockPos.betweenClosedStream(here.offset(-2, -1, -2), here.offset(2, 1, 2)).map(BlockPos::immutable)
                .filter(pos -> player.level().getBlockState(pos).canBeReplaced() && solid(player, pos.below())
                        && !player.getBoundingBox().intersects(new AABB(pos)))
                .min(Comparator.comparingDouble(pos -> pos.distSqr(here))).orElse(null);
    }

    private ToolResult make(String item, int needed) {
        errand = new MakeTask(item, needed, memory, places);
        return ToolResult.ok("making");
    }

    private static int count(AiPlayer player, String item) {
        return Items.count(player, Items.item(item));
    }

    private static String lighter(AiPlayer player) {
        return count(player, "minecraft:flint_and_steel") > 0 ? "minecraft:flint_and_steel"
                : count(player, "minecraft:fire_charge") > 0 ? "minecraft:fire_charge" : null;
    }

    private ToolResult choose(AiPlayer player) {
        BlockPos here = player.blockPosition();
        List<BlockPos> near = BlockPos.betweenClosedStream(here.offset(-SEARCH, -1, -SEARCH),
                        here.offset(SEARCH, 1, SEARCH)).map(BlockPos::immutable)
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(here))).toList();
        for (BlockPos pos : near) {
            for (Direction along : List.of(Direction.EAST, Direction.SOUTH)) {
                Direction front = along.getClockWise();
                if (fits(player, pos, along, front)) {
                    plan(pos, along, front);
                    return null;
                }
            }
        }
        return ToolResult.fail("No flat open spot for a portal within " + SEARCH + " blocks, try ai_level first");
    }

    private static boolean fits(AiPlayer player, BlockPos pos, Direction along, Direction front) {
        for (int side = -1; side <= 2; side++) {
            BlockPos column = pos.relative(along, side);
            if (!solid(player, column.below()) || side >= 0 && side <= 1 && !solid(player, column.below(2))) {
                return false;
            }
            for (int up = 0; up <= 3; up++) {
                if (!open(player, column.above(up))) {
                    return false;
                }
            }
            BlockPos beside = column.relative(front, 2);
            if (!solid(player, beside.below()) || !open(player, beside) || !open(player, beside.above())
                    || !open(player, column.relative(front))) {
                return false;
            }
        }
        return true;
    }

    private static boolean solid(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        return state.isCollisionShapeFullBlock(player.level(), pos) && !state.hasBlockEntity();
    }

    private static boolean open(AiPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        return state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    private void plan(BlockPos pos, Direction along, Direction front) {
        origin = pos;
        stand = pos.relative(front, 2);
        for (int side = 0; side <= 1; side++) {
            BlockPos cell = pos.relative(along, side).below();
            placements.add(new Placement(cell, cell.below(), Direction.UP, false));
        }
        for (int side : new int[]{-1, 2}) {
            for (int up = 0; up <= 2; up++) {
                BlockPos cell = pos.relative(along, side).above(up);
                placements.add(new Placement(cell, cell.below(), Direction.UP, false));
            }
        }
        BlockPos corner = pos.relative(along, -1).above(3);
        placements.add(new Placement(corner, corner.below(), Direction.UP, true));
        placements.add(new Placement(pos.above(3), corner, along, false));
        placements.add(new Placement(pos.relative(along).above(3), pos.above(3), along, false));
    }

    private ToolResult build(AiPlayer player) {
        if (!player.blockPosition().equals(stand) && step < placements.size()) {
            return walk(player);
        }
        Walker.halt(player);
        if (step >= placements.size()) {
            return light(player);
        }
        Placement next = placements.get(step);
        BlockState there = player.level().getBlockState(next.cell());
        if (next.filler() ? !there.canBeReplaced() : there.is(Blocks.OBSIDIAN)) {
            step++;
            tries = 0;
            return null;
        }
        if (!there.canBeReplaced()) {
            sifted = null;
            errand = new BreakTask(next.cell());
            return null;
        }
        if (tries++ > PATIENCE) {
            return ToolResult.fail("Could not place a block at " + next.cell().toShortString());
        }
        String item = next.filler() ? FILLERS.stream().filter(filler -> count(player, filler) > 0).findFirst()
                .orElse(OBSIDIAN) : OBSIDIAN;
        Hands.useBlock(player, next.support(), next.face(), false, Items.item(item));
        return null;
    }

    private ToolResult walk(AiPlayer player) {
        if (walker == null) {
            Cell aim = new Cell(stand.getX(), stand.getY(), stand.getZ());
            walker = new Walker(cell -> cell.equals(aim), aim);
        }
        Walker.State state = walker.tick(player);
        if (state == Walker.State.FAILED) {
            return ToolResult.fail("Cannot reach the portal spot");
        }
        if (state == Walker.State.ARRIVED) {
            walker = null;
        }
        return null;
    }

    private ToolResult light(AiPlayer player) {
        if (player.level().getBlockState(origin).is(Blocks.NETHER_PORTAL)) {
            return ToolResult.ok("Nether portal lit at " + origin.toShortString() + ", use ai_portal to go through");
        }
        String lighter = lighter(player);
        if (lighter == null || tries++ > PATIENCE) {
            return ToolResult.fail("The frame is built at " + origin.toShortString() + " but did not light");
        }
        Hands.useBlock(player, origin.below(), Direction.UP, false, Items.item(lighter));
        return null;
    }
}
