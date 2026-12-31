package com.fhfelipefh.testmcp.client.companion;

import java.util.List;
import java.util.HashSet;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Set;

public class FieldTask implements Task {

    private static final String CANE = "sugar_cane";
    private static final String WART = "nether_wart";
    private static final Map<String, String> SEEDS = Map.of("wheat", "wheat_seeds", "carrot", "carrot",
            "potato", "potato", "beetroot", "beetroot_seeds", "pumpkin", "pumpkin_seeds", "melon", "melon_seeds",
            CANE, CANE, WART, WART);
    private static final Set<String> STEMS = Set.of("pumpkin", "melon");
    private static final double REACH = 4.2;
    private static final int HYDRATION = 4;
    private static final int SCAN = 16;
    private static final int PATIENCE = 200;
    private static final List<String> HOES = List.of("minecraft:wooden_hoe", "minecraft:stone_hoe",
            "minecraft:iron_hoe");

    private final String crop;
    private final int width;
    private final int depth;
    private final ChestMemory memory;
    private final PlaceStore places;
    private Deque<BlockPos> cells;
    private BlockPos water;
    private Task errand;
    private Walker walker;
    private int stalled;
    private int sown;
    private int skipped;
    private int hoe;

    public FieldTask(String crop, int width, int depth, ChestMemory memory, PlaceStore places) {
        if (!SEEDS.containsKey(crop)) {
            throw new IllegalArgumentException("crop must be one of " + SEEDS.keySet());
        }
        this.crop = crop;
        this.width = width;
        this.depth = depth;
        this.memory = memory;
        this.places = places;
    }

    @Override
    public String describe() {
        return "planting " + crop + ", " + sown + " sown" + (errand == null ? "" : ", " + errand.describe());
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
            boolean hoeing = errand instanceof MakeTask && hoe < HOES.size() - 1
                    && !holdsHoe(player);
            errand = null;
            if (result.error() && hoeing) {
                hoe++;
                return null;
            }
            return result.error() ? ToolResult.fail("Could not prepare the field. " + result.text()) : null;
        }
        if (cells == null) {
            if (Items.count(player, Items.item(SEEDS.get(crop))) == 0) {
                return ToolResult.fail("You need " + SEEDS.get(crop) + " to plant " + crop);
            }
            plan(player);
            return null;
        }
        if (!wild()) {
            ToolResult pending = prepare(player);
            if (pending != null) {
                return pending.error() ? pending : null;
            }
        }
        return sow(player);
    }

    private void plan(AiPlayer player) {
        cells = new ArrayDeque<>();
        BlockPos here = player.blockPosition();
        if (wild()) {
            for (BlockPos pos : BlockPos.betweenClosed(here.offset(-SCAN, -3, -SCAN), here.offset(SCAN, 1, SCAN))) {
                if (crop.equals(CANE) ? bank(player, pos) : soul(player, pos)) {
                    cells.add(pos.immutable());
                }
            }
            return;
        }
        BlockPos from = here.offset(-(width / 2), 0, -(depth / 2));
        BlockPos centre = from.offset(width / 2, -1, depth / 2);
        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) {
                BlockPos cell = from.offset(x, -1, z);
                if (!cell.equals(centre) && (!STEMS.contains(crop) || z % 2 == 0)) {
                    cells.add(cell);
                }
            }
        }
        if (cells.stream().anyMatch(cell -> !watered(player, cell))) {
            water = centre;
        }
        errand = new LevelTask(from, from.offset(width - 1, 0, depth - 1));
    }

    private boolean wild() {
        return crop.equals(CANE) || crop.equals(WART);
    }

    private static boolean soul(AiPlayer player, BlockPos pos) {
        return player.level().getBlockState(pos).is(Blocks.SOUL_SAND)
                && player.level().getBlockState(pos.above()).isAir();
    }

    private static boolean bank(AiPlayer player, BlockPos pos) {
        BlockState ground = player.level().getBlockState(pos);
        return (ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(Blocks.GRASS_BLOCK))
                && player.level().getBlockState(pos.above()).isAir() && Direction.Plane.HORIZONTAL.stream()
                .anyMatch(side -> player.level().getFluidState(pos.relative(side)).is(FluidTags.WATER));
    }

    private static boolean watered(AiPlayer player, BlockPos pos) {
        return BlockPos.betweenClosedStream(pos.offset(-HYDRATION, 0, -HYDRATION),
                        pos.offset(HYDRATION, 0, HYDRATION))
                .anyMatch(near -> player.level().getFluidState(near).is(FluidTags.WATER));
    }

    private ToolResult prepare(AiPlayer player) {
        if (!holdsHoe(player)) {
            errand = new MakeTask(HOES.get(hoe), 1, memory, places);
            return ToolResult.ok("hoe");
        }
        if (water == null) {
            return null;
        }
        if (player.level().getFluidState(water).isSource()) {
            water = null;
            return null;
        }
        if (Items.count(player, Items.item("water_bucket")) == 0) {
            errand = Items.count(player, Items.item("bucket")) == 0
                    ? new MakeTask("minecraft:bucket", 1, memory, places) : new BucketTask("water", true);
            return ToolResult.ok("water");
        }
        if (!player.level().getBlockState(water).canBeReplaced()) {
            errand = new BreakTask(water);
            return ToolResult.ok("dig");
        }
        ToolResult walking = approach(player, water);
        if (walking != null) {
            return walking;
        }
        Decorating.pour(player, water, Items.item("water_bucket"), new HashSet<>());
        return player.level().getFluidState(water).isSource() ? ToolResult.ok("poured")
                : ToolResult.fail("Could not pour the water");
    }

    private static boolean holdsHoe(AiPlayer player) {
        return Items.hold(player, stack -> !stack.isEmpty() && stack.typeHolder().is(ItemTags.HOES));
    }

    private ToolResult approach(AiPlayer player, BlockPos pos) {
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) <= REACH) {
            Walker.halt(player);
            walker = null;
            stalled = 0;
            return null;
        }
        if (walker == null) {
            walker = BreakTask.reaching(pos);
        }
        Walker.State state = walker.tick(player);
        if (state == Walker.State.ARRIVED) {
            walker = null;
            stalled = 0;
            return null;
        }
        if (state == Walker.State.FAILED || ++stalled > PATIENCE) {
            walker = null;
            stalled = 0;
            return ToolResult.fail("Cannot reach " + pos.toShortString());
        }
        return ToolResult.ok("walking");
    }

    private ToolResult sow(AiPlayer player) {
        BlockPos cell = cells.peek();
        String seed = SEEDS.get(crop);
        if (cell == null || Items.count(player, Items.item(seed)) == 0) {
            return ToolResult.ok("Sowed " + sown + " " + crop + (cell == null ? "" : ", ran out of " + seed)
                    + (skipped > 0 ? ", left " + skipped + " spots" : ""));
        }
        ToolResult walking = approach(player, cell);
        if (walking != null) {
            if (walking.error()) {
                skipped++;
                cells.poll();
            }
            return null;
        }
        BlockState ground = player.level().getBlockState(cell);
        if (!wild() && !ground.is(Blocks.FARMLAND)) {
            if (!holdsHoe(player)
                    || Interactions.use(player, cell, player.getMainHandItem().getItem()).error()
                    || !player.level().getBlockState(cell).is(Blocks.FARMLAND)) {
                skipped++;
                cells.poll();
            }
            return null;
        }
        if (Interactions.use(player, cell, Items.item(seed)).error() || player.level().getBlockState(cell.above()).isAir()) {
            skipped++;
        } else {
            sown++;
        }
        cells.poll();
        return null;
    }
}
