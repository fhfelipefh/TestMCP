package com.fhfelipefh.testmcp.client.companion;

import java.util.LinkedHashMap;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import java.util.Comparator;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

public class DecorateTask implements Task {

    private static final int LOOM_SCAN = 24;
    private static final double REACH = 4.5;

    private enum Stage {
        SHOP, SIGNS, BANNERS, WATER, CLEANUP
    }

    private final Site site;
    private final ChestMemory memory;
    private final PlaceStore places;
    private Cell post;
    private final Set<String> skipped = new TreeSet<>();
    private final Set<Item> tried = new HashSet<>();
    private final Set<BlockPos> poured = new HashSet<>();
    private Stage stage = Stage.SHOP;
    private Task errand;
    private Item fetching;
    private Walker walker;
    private Pickup pickup;
    private BlockPos borrowed;
    private BlockPos dropped;
    private boolean dried;
    private boolean displayed;

    public DecorateTask(Site site, ChestMemory memory, PlaceStore places) {
        this.site = site;
        this.memory = memory;
        this.places = places;
    }

    Set<String> skipped() {
        return skipped;
    }

    @Override
    public String describe() {
        return "decorating " + site.name() + (errand == null ? "" : ", " + errand.describe());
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
        if (pickup != null) {
            if (pickup.tick(player)) {
                pickup = null;
            }
            return null;
        }
        if (errand == null && post != null) {
            Cell home = post;
            post = null;
            if (ReturnTask.far(player, home)) {
                fetching = null;
                errand = new ReturnTask(home);
                return null;
            }
        }
        if (errand != null) {
            ToolResult result = errand.tick(player);
            if (result != null) {
                errand = null;
                if (result.error() && fetching != null) {
                    skipped.add(Items.id(fetching));
                    dried |= fetching == Items.item("water_bucket");
                }
                if (dropped != null) {
                    pickup = new Pickup(Vec3.atCenterOf(dropped), 4);
                    dropped = null;
                }
            }
            return null;
        }
        return switch (stage) {
            case SHOP -> shop(player);
            case SIGNS -> {
                Decorating.signs(player, site, skipped);
                Decorating.program(player, site, skipped);
                Decorating.stock(player, site, skipped);
                stage = Stage.BANNERS;
                yield null;
            }
            case BANNERS -> banners(player);
            case WATER -> water(player);
            case CLEANUP -> cleanup(player);
        };
    }

    private ToolResult shop(AiPlayer player) {
        if (!player.gameMode.isCreative()) {
            Map<Item, Integer> needs = Decorating.needs(player, site);
            Displaying.needs(player.level(), site).forEach((item, count) -> needs.merge(item, count, Integer::sum));
            if (!Decorating.banners(player.level(), site).isEmpty() && loom(player).isEmpty()) {
                needs.put(Items.item("loom"), 1);
            }
            for (Map.Entry<Item, Integer> wanted : needs.entrySet()) {
                if (Items.count(player, wanted.getKey()) < wanted.getValue() && tried.add(wanted.getKey())) {
                    fetching = wanted.getKey();
                    errand = new MakeTask(Items.id(fetching), wanted.getValue(), memory, places);
                    post = Walker.cell(player);
                    return null;
                }
            }
        }
        stage = Stage.SIGNS;
        return null;
    }

    private ToolResult banners(AiPlayer player) {
        if (Decorating.banners(player.level(), site).isEmpty()) {
            stage = Stage.WATER;
            return null;
        }
        if (!player.gameMode.isCreative()) {
            Optional<BlockPos> loom = loom(player);
            if (loom.isEmpty() && borrowed == null && Items.count(player, Items.item("loom")) > 0) {
                Toolsmith.placeStation(player, "loom");
                loom = loom(player);
                borrowed = loom.filter(player.stations::contains).orElse(null);
            }
            if (loom.isEmpty()) {
                skipped.add("minecraft:loom");
                stage = Stage.WATER;
                return null;
            }
            if (player.getEyePosition().distanceTo(Vec3.atCenterOf(loom.get())) > REACH) {
                if (walker == null) {
                    walker = BreakTask.reaching(loom.get());
                }
                Walker.State walking = walker.tick(player);
                if (walking == Walker.State.FAILED) {
                    skipped.add("minecraft:loom out of reach");
                    stage = Stage.WATER;
                    walker = null;
                }
                return null;
            }
            Walker.halt(player);
            walker = null;
        }
        Decorating.weave(player, site, skipped);
        stage = Stage.WATER;
        return null;
    }

    private ToolResult water(AiPlayer player) {
        Map<BlockPos, Item> wanted = new LinkedHashMap<>();
        Decorating.soaking(player.level(), site).forEach(pos -> wanted.put(pos, Items.item("water_bucket")));
        Decorating.fluids(player.level(), site).forEach(detail -> wanted.put(detail.pos(),
                Decorating.bucket(detail.wanted()).orElseThrow()));
        List<BlockPos> left = wanted.keySet().stream().filter(pos -> !poured.contains(pos))
                .filter(pos -> !dried || wanted.get(pos) != Items.item("water_bucket")).toList();
        if (left.isEmpty()) {
            stage = Stage.CLEANUP;
            return null;
        }
        Item bucket = wanted.get(left.getFirst());
        if (!player.gameMode.isCreative() && bucket == Items.item("water_bucket") && Items.count(player, bucket) == 0) {
            if (Items.count(player, Items.item("bucket")) == 0 || !BucketTask.reservoir(player)) {
                skipped.add("minecraft:water_bucket");
                dried = true;
                return null;
            }
            fetching = Items.item("water_bucket");
            errand = new BucketTask("water", true);
            return null;
        }
        Decorating.pour(player, left.getFirst(), bucket, skipped);
        poured.add(left.getFirst());
        return null;
    }

    private ToolResult cleanup(AiPlayer player) {
        if (!displayed) {
            displayed = true;
            Displaying.place(player, site, skipped);
        }
        if (borrowed != null && player.level().getBlockState(borrowed).is(Blocks.LOOM)) {
            fetching = null;
            errand = new BreakTask(borrowed);
            dropped = borrowed;
            player.stations.remove(borrowed);
            borrowed = null;
            return null;
        }
        Walker.halt(player);
        return ToolResult.ok("decorated " + site.name());
    }

    private static Optional<BlockPos> loom(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        return BlockPos.betweenClosedStream(origin.offset(-LOOM_SCAN, -LOOM_SCAN / 2, -LOOM_SCAN),
                        origin.offset(LOOM_SCAN, LOOM_SCAN / 2, LOOM_SCAN))
                .filter(pos -> player.level().getBlockState(pos).is(Blocks.LOOM)).map(BlockPos::immutable)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
    }
}
