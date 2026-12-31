package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.core.Direction;
import java.util.Set;
import java.util.HashSet;
import java.util.Comparator;
import net.minecraft.world.phys.AABB;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class SeedTask implements Task {

    static final List<String> SEEDS = List.of("minecraft:wheat_seeds", "minecraft:beetroot_seeds",
            "minecraft:pumpkin_seeds", "minecraft:melon_seeds");
    static final int KEEP = 64;
    private static final String PLACE = "sementes";
    private static final int SCAN = 16;
    private static final double REACH = 4.3;

    private final ChestMemory memory;
    private final PlaceStore places;
    private Task making;
    private Walker walker;
    private BlockPos chest;
    private BlockPos spot;
    private int stored;
    private final Set<BlockPos> filled = new HashSet<>();

    public SeedTask(ChestMemory memory, PlaceStore places) {
        this.memory = memory;
        this.places = places;
    }

    static boolean surplus(AiPlayer player) {
        return SEEDS.stream().anyMatch(seed -> Items.count(player, Items.item(seed)) > KEEP);
    }

    @Override
    public String describe() {
        return "storing spare seeds";
    }

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (!surplus(player)) {
            return ToolResult.ok(stored > 0 ? "Stored " + stored + " seeds in the chest at " + chest.toShortString()
                    : "No spare seeds");
        }
        if (chest == null) {
            chest = find(player);
        }
        if (chest == null) {
            return provide(player);
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(chest)) > REACH) {
            if (walker == null) {
                walker = BreakTask.reaching(chest);
            }
            return walker.tick(player) == Walker.State.FAILED ? ToolResult.fail("Cannot reach the seed chest") : null;
        }
        Walker.halt(player);
        walker = null;
        for (String seed : SEEDS) {
            int spare = Items.count(player, Items.item(seed)) - KEEP;
            if (spare > 0) {
                Interactions.container(player, chest, "put", Items.item(seed), spare);
                stored += spare - Math.max(0, Items.count(player, Items.item(seed)) - KEEP);
            }
        }
        if (surplus(player)) {
            filled.add(chest);
            chest = null;
            spot = null;
            making = null;
        }
        return null;
    }

    private static BlockPos free(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        return BlockPos.betweenClosedStream(origin.offset(-SCAN, -2, -SCAN), origin.offset(SCAN, 2, SCAN))
                .filter(pos -> player.level().getBlockState(pos).isAir()
                        && player.level().getBlockState(pos.above()).isAir()
                        && !player.level().getBlockState(pos.below()).canBeReplaced()
                        && !player.level().getBlockState(pos.below()).is(Blocks.FARMLAND)
                        && player.level().getBlockState(pos.below()).getMenuProvider(player.level(), pos.below()) == null
                        && Direction.Plane.HORIZONTAL.stream()
                        .noneMatch(side -> player.level().getBlockState(pos.relative(side)).is(Blocks.CHEST)))
                .map(BlockPos::immutable).min(Comparator.comparingDouble(pos -> pos.distSqr(origin))).orElse(null);
    }

    private BlockPos find(AiPlayer player) {
        String world = player.level().getServer().getWorldData().getLevelName();
        PlaceStore.Place saved = places.forWorld(world).get(PLACE);
        if (saved != null) {
            BlockPos pos = new BlockPos(saved.x(), saved.y(), saved.z());
            if (!filled.contains(pos) && player.level().getBlockEntity(pos) instanceof Container) {
                return pos;
            }
        }
        BlockPos origin = player.blockPosition();
        return BlockPos.betweenClosedStream(origin.offset(-SCAN, -4, -SCAN), origin.offset(SCAN, 4, SCAN))
                .filter(pos -> player.level().getBlockState(pos).is(Blocks.CHEST) && !filled.contains(pos)
                        && holdsSeeds(player, pos))
                .map(BlockPos::immutable).findFirst().orElse(null);
    }

    private static boolean holdsSeeds(AiPlayer player, BlockPos pos) {
        if (!(player.level().getBlockEntity(pos) instanceof Container container)) {
            return false;
        }
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (SEEDS.contains(Items.id(container.getItem(slot).getItem()))) {
                return true;
            }
        }
        return false;
    }

    private ToolResult provide(AiPlayer player) {
        if (Items.count(player, Items.item("chest")) == 0) {
            if (making == null) {
                making = new MakeTask("minecraft:chest", 1, memory, places);
            }
            ToolResult made = making.tick(player);
            return made != null && made.error() ? made : null;
        }
        if (spot == null) {
            spot = free(player);
            if (spot == null) {
                return ToolResult.fail("No free ground for a seed chest");
            }
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(spot)) > REACH
                || player.getBoundingBox().intersects(new AABB(spot))) {
            if (walker == null) {
                walker = Gates.to(spot.north(2), 0.8);
            }
            Walker.State state = walker.tick(player);
            if (state == Walker.State.MOVING) {
                return null;
            }
            walker = null;
            if (state == Walker.State.FAILED || player.getBoundingBox().intersects(new AABB(spot))) {
                return ToolResult.fail("Cannot get next to the spot for the seed chest");
            }
        }
        Walker.halt(player);
        if (Interactions.use(player, spot.below(), Items.item("chest")).error()
                || !player.level().getBlockState(spot).is(Blocks.CHEST)) {
            return ToolResult.fail("Could not place the seed chest at " + spot.toShortString());
        }
        chest = spot;
        places.put(player.level().getServer().getWorldData().getLevelName(), PLACE,
                new PlaceStore.Place(chest.getX(), chest.getY(), chest.getZ()));
        return null;
    }
}
