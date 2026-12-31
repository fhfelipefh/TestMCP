package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.minecraft.world.phys.Vec3;
import com.fhfelipefh.testmcp.trigger.TriggerParser;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.BlockPos;
import java.util.Optional;
import net.minecraft.world.level.block.Blocks;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.IntConsumer;

public class BlueprintTask implements Task {

    private static final int BATCH_BLOCKS = 256;
    private static final int BATCH_ITEMS = 8;
    private static final int SCAFFOLD_HEIGHT = 5;
    private static final int SCAFFOLD_DIRT = 16;
    private static final double THREAT = 8;
    private static final int LOOK_TICKS = 10;
    private static final int FIGHT_TICKS = 200;

    private final Site site;
    private final ChestMemory memory;
    private final PlaceStore places;
    private Cell post;
    private final IntConsumer progress;
    private final Runnable finished;
    private final List<BuildTask.Placement> placements;
    private final TreeSet<String> missing = new TreeSet<>();
    private DecorateTask decorator;
    private boolean decorated;
    private List<BuildTask.Placement> batch;
    private final List<Map.Entry<Item, Integer>> shopping = new ArrayList<>();
    private Task errand;
    private Item fetching;
    private BuildTask building;
    private int reported;
    private int stalled = -1;
    private String lastBuild = "";
    private boolean repaired;
    private Task fight;
    private Pickup pickup;
    private BlockPos dropped;
    private int fighting;
    private int watch;

    public BlueprintTask(Site site, ChestMemory memory, PlaceStore places, IntConsumer progress, Runnable finished) {
        this.site = site;
        this.memory = memory;
        this.places = places;
        this.progress = progress;
        this.finished = finished;
        placements = site.placements();
        placements.sort(BuildTask.order());
    }

    @Override
    public String describe() {
        return "building " + site.name() + ", " + reported + "%"
                + (errand == null ? "" : ", " + errand.describe());
    }

    @Override
    public void resume() {
        if (errand != null) {
            errand.resume();
        }
        if (decorator != null) {
            decorator.resume();
        }
        if (building != null) {
            building.resume();
        }
    }

    public static boolean done(AiPlayer player, BuildTask.Placement placement) {
        BlockState state = player.level().getBlockState(placement.pos());
        return state.is(placement.block())
                && (placement.state() == null || !Placing.doubleSlab(placement.state()) || Placing.doubleSlab(state));
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (fight != null) {
            if (fight.tick(player) != null || ++fighting > FIGHT_TICKS) {
                fight = null;
                resume();
            }
            return null;
        }
        if (!player.gameMode.isCreative() && ++watch % LOOK_TICKS == 0 && threatened(player)) {
            Walker.halt(player);
            fight = new HuntTask(TriggerParser.HOSTILE, 1);
            fighting = 0;
            return null;
        }
        if (pickup != null) {
            if (pickup.tick(player)) {
                pickup = null;
            }
            return null;
        }
        if (errand == null && post != null && pickup == null) {
            Cell home = post;
            post = null;
            if (ReturnTask.far(player, home)) {
                fetching = null;
                errand = new ReturnTask(home);
            }
        }
        if (errand != null) {
            ToolResult result = errand.tick(player);
            if (result != null) {
                if (result.error() && fetching != null) {
                    missing.add(Items.id(fetching));
                }
                errand = null;
                if (dropped != null) {
                    pickup = new Pickup(Vec3.atCenterOf(dropped), 4);
                    dropped = null;
                }
            }
            return null;
        }
        if (building != null) {
            ToolResult result = building.tick(player);
            if (result != null) {
                lastBuild = result.text();
                building = null;
                batch = null;
                report(player);
            }
            return null;
        }
        if (decorator != null && !decorated) {
            decorated = decorator.tick(player) != null;
            return null;
        }
        if (batch == null) {
            return plan(player);
        }
        while (!shopping.isEmpty()) {
            Map.Entry<Item, Integer> wanted = shopping.removeFirst();
            if (Items.count(player, wanted.getKey()) < wanted.getValue()) {
                fetching = wanted.getKey();
                errand = new MakeTask(Items.id(fetching), wanted.getValue(), memory, places);
                post = Walker.cell(player);
                return null;
            }
        }
        building = new BuildTask(batch, false);
        return null;
    }

    private static boolean threatened(AiPlayer player) {
        return !player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(THREAT),
                entity -> entity instanceof Enemy && !(entity instanceof NeutralMob) && entity.isAlive()
                        && player.hasLineOfSight(entity)).isEmpty();
    }

    private void report(AiPlayer player) {
        int percent = (int) (100 * placements.stream().filter(placement -> done(player, placement)).count()
                / placements.size());
        if (percent / 25 > reported / 25 && percent < 100) {
            progress.accept(percent);
        }
        reported = percent;
    }

    private String uncopied() {
        return decorator == null || decorator.skipped().isEmpty() ? ""
                : ". Not copied, missing or impossible: " + decorator.skipped();
    }

    private void settle(AiPlayer player) {
        placements.stream().filter(placement -> placement.state() != null)
                .forEach(placement -> Placing.adjust(player, placement.pos(), placement.state()));
    }

    private ToolResult plan(AiPlayer player) {
        List<BuildTask.Placement> left = placements.stream().filter(placement -> !done(player, placement)).toList();
        if (left.isEmpty()) {
            List<BuildTask.Placement> turned = placements.stream().filter(placement -> placement.state() != null
                    && !Placing.matches(placement.state(), player.level().getBlockState(placement.pos()))).toList();
            if (!repaired && !turned.isEmpty()) {
                repaired = true;
                batch = turned;
                building = new BuildTask(turned, false);
                return null;
            }
            settle(player);
            if (decorator == null) {
                decorator = new DecorateTask(site, memory, places);
                return null;
            }
            Optional<BlockPos> table = player.stations.stream()
                    .filter(pos -> player.level().getBlockState(pos).is(Blocks.CRAFTING_TABLE)).findFirst();
            if (table.isPresent()) {
                player.stations.remove(table.get());
                fetching = null;
                errand = new BreakTask(table.get());
                dropped = table.get();
                return null;
            }
            finished.run();
            return ToolResult.ok(site.name() + " finished, " + placements.size() + " blocks"
                    + uncopied());
        }
        boolean creative = player.gameMode.isCreative();
        Map<Item, Integer> needs = new LinkedHashMap<>();
        List<BuildTask.Placement> next = new ArrayList<>();
        for (BuildTask.Placement placement : left) {
            Item item = placement.block().asItem();
            boolean available = creative || !missing.contains(Items.id(item)) || Items.count(player, item) > 0;
            if (!available || !needs.containsKey(item) && needs.size() >= BATCH_ITEMS) {
                continue;
            }
            Blueprints.items(placement.state()).forEach(needed -> needs.merge(needed,
                    Blueprints.cost(placement.state()), Integer::sum));
            next.add(placement);
            if (next.size() >= BATCH_BLOCKS) {
                break;
            }
        }
        if ((next.isEmpty() || left.size() == stalled) && !repaired) {
            List<BuildTask.Placement> turned = placements.stream().filter(placement -> placement.state() != null
                    && done(player, placement)
                    && !Placing.matches(placement.state(), player.level().getBlockState(placement.pos()))).toList();
            if (!turned.isEmpty()) {
                repaired = true;
                batch = turned;
                building = new BuildTask(turned, false);
                return null;
            }
        }
        if (next.isEmpty() || left.size() == stalled) {
            settle(player);
            if (decorator == null) {
                decorator = new DecorateTask(site, memory, places);
                return null;
            }
            return ToolResult.fail(site.name() + " paused, " + left.size() + " of " + placements.size()
                    + " blocks left" + (missing.isEmpty() ? "" : ", missing " + missing) + uncopied() + ". " + lastBuild
                    + ". Say /ia continue after fixing it");
        }
        stalled = building == null && !lastBuild.isEmpty() ? left.size() : -1;
        batch = next;
        shopping.clear();
        if (!creative) {
            needs.forEach((item, count) -> shopping.add(Map.entry(item, Math.min(count,
                    item.getDefaultInstance().getMaxStackSize() * 4))));
            boolean tall = next.stream().anyMatch(placement ->
                    placement.pos().getY() - site.corner().getY() >= SCAFFOLD_HEIGHT);
            if (tall && !missing.contains("minecraft:dirt")) {
                shopping.add(Map.entry(Blocks.DIRT.asItem(), SCAFFOLD_DIRT));
            }
        }
        return null;
    }
}
