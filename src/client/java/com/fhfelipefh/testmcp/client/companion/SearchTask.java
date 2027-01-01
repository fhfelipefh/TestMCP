package com.fhfelipefh.testmcp.client.companion;

import java.util.stream.Collectors;
import java.util.Collection;
import java.util.ArrayList;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.component.DataComponents;
import com.fhfelipefh.testmcp.trigger.Phrases;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.path.Spiral;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class SearchTask implements Task {

    private static final int CHUNKS = 4;
    private static final int FAR_CHUNKS = 10;
    private static final int LOOK = 40;
    private static final int FLIGHT_STEP = 128;
    private static final int LEG_TICKS = 400;
    private static final int TICKS_PER_BLOCK = 8;
    private static final int ROCKETS = 16;
    private static final int LOST_LEGS = 8;
    private static final double CLOSE = 3.0;
    private static final double NEARBY = 8.0;
    private static final double PASS = 40;

    private final String name;
    private final Set<Block> blocks = new HashSet<>();
    private final EntityType<?> creature;
    private final int radius;
    private final PlaceStore places;

    private List<Cell> waypoints;
    private Cell start;
    private Walker walker;
    private Task travel;
    private boolean flying;
    private BlockPos found;
    private int leg;
    private int ticks;
    private int legTicks;
    private int lost;
    private int chunks = CHUNKS;
    private boolean dig;
    private Task digging;

    private SearchTask(String name, int radius, PlaceStore places, Set<Block> blocks) {
        this.name = name;
        this.radius = radius;
        this.places = places;
        this.blocks.addAll(blocks);
        this.creature = null;
    }

    public static SearchTask any(String label, Collection<String> ids, int radius, PlaceStore places) {
        return new SearchTask(label, radius, places, ids.stream().map(Items::block).collect(Collectors.toSet()));
    }

    public SearchTask(String target, int radius, PlaceStore places) {
        this.places = places;
        Identifier id = Identifier.parse(target);
        this.name = id.toString();
        this.radius = radius;
        if (BuiltInRegistries.BLOCK.containsKey(id)) {
            blocks.add(BuiltInRegistries.BLOCK.getValue(id));
            Identifier deep = id.withPath(path -> "deepslate_" + path);
            if (BuiltInRegistries.BLOCK.containsKey(deep)) {
                blocks.add(BuiltInRegistries.BLOCK.getValue(deep));
            }
            creature = null;
        } else if (BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
            creature = BuiltInRegistries.ENTITY_TYPE.getValue(id);
        } else {
            throw new IllegalArgumentException("No block or creature called " + target);
        }
    }

    public SearchTask digging(boolean wanted) {
        dig = wanted && creature == null;
        return this;
    }

    @Override
    public void resume() {
        walker = null;
        travel = null;
        digging = null;
    }

    @Override
    public String describe() {
        return found == null ? "searching for " + name + ", " + leg + " of "
                + (waypoints == null ? 0 : waypoints.size()) + " places visited"
                : "walking to the " + name + " at " + found.toShortString();
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (digging != null) {
            return digging.tick(player);
        }
        if (waypoints == null) {
            plan(player);
        }
        if (found == null) {
            if (ticks % LOOK == 0) {
                found = look(player).orElse(null);
                if (found != null) {
                    walker = null;
                    travel = player.isFallFlying() ? FlyTask.touchDown(player) : null;
                }
            }
            ticks++;
        }
        return found == null ? wander(player) : approach(player);
    }

    private void plan(AiPlayer player) {
        start = Walker.cell(player);
        chunks = Math.clamp(player.level().getServer().getPlayerList().getViewDistance() - 2, CHUNKS, FAR_CHUNKS);
        int step = (chunks + 1) * 16;
        flying = !player.isPassenger() && player.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER)
                && Items.count(player, Items.item("firework_rocket")) >= ROCKETS && FireWard.covered(player);
        waypoints = new ArrayList<>(Spiral.waypoints(start, flying ? Math.max(FLIGHT_STEP, step) : step, radius));
        PlaceStore.Place seen = places.forWorld(world(player)).get(memory(player));
        if (seen != null && Math.hypot(seen.x() - start.x(), seen.z() - start.z()) <= radius) {
            waypoints.addFirst(new Cell(seen.x(), seen.y(), seen.z()));
        }
    }

    private static String world(AiPlayer player) {
        return player.level().getServer().getWorldData().getLevelName();
    }

    private String memory(AiPlayer player) {
        return Phrases.normalize("seen " + name.substring(name.indexOf(':') + 1) + " "
                + player.level().dimension().identifier().getPath());
    }

    private ToolResult wander(AiPlayer player) {
        if (leg >= waypoints.size() || lost >= LOST_LEGS) {
            return ToolResult.fail("No " + name + " seen within " + radius + " blocks of " + start
                    + (lost >= LOST_LEGS ? ", and there is no way further" : ""));
        }
        Cell next = waypoints.get(leg);
        if (legTicks == 0) {
            walker = null;
            travel = null;
        }
        if (travel instanceof FlyTask flight && player.isFallFlying() && leg + 1 < waypoints.size()
                && Math.hypot(next.x() - player.getX(), next.z() - player.getZ()) <= PASS) {
            Cell onward = waypoints.get(leg + 1);
            flight.redirect(onward.x() + 0.5, onward.z() + 0.5);
            lost = 0;
            leg++;
            legTicks = 1;
            return null;
        }
        Boolean arrived = move(player, next);
        legTicks++;
        long limit = LEG_TICKS + (long) TICKS_PER_BLOCK * Math.round(Math.hypot(next.x() - player.getX(),
                next.z() - player.getZ()));
        if (arrived != null || legTicks >= Math.max(limit, LEG_TICKS * 2)) {
            lost = Boolean.TRUE.equals(arrived) ? 0 : lost + 1;
            leg++;
            legTicks = 0;
        }
        return null;
    }

    private Boolean move(AiPlayer player, Cell next) {
        if (player.isPassenger() || flying) {
            if (travel == null) {
                travel = player.isPassenger() ? new DriveTask(next.x() + 0.5, next.z() + 0.5)
                        : new FlyTask(next.x() + 0.5, next.z() + 0.5, player.level().getMinY());
            }
            ToolResult result = travel.tick(player);
            return result == null ? null : !result.error();
        }
        if (walker == null) {
            walker = new Walker(cell -> Math.hypot(cell.x() - next.x(), cell.z() - next.z()) <= NEARBY,
                    new Cell(next.x(), Walker.cell(player).y(), next.z()));
        }
        Walker.State state = walker.tick(player);
        return state == Walker.State.MOVING ? null : state == Walker.State.ARRIVED;
    }

    private ToolResult approach(AiPlayer player) {
        if (travel != null && travel.tick(player) == null) {
            return null;
        }
        travel = null;
        String where = "Found " + name + " at " + found.toShortString() + ", "
                + Math.round(Math.hypot(found.getX() - start.x(), found.getZ() - start.z())) + " blocks from " + start;
        Cell aim = new Cell(found.getX(), found.getY(), found.getZ());
        if (walker == null) {
            places.put(world(player), memory(player),
                    new PlaceStore.Place(found.getX(), found.getY(), found.getZ()));
            if (player.isPassenger()) {
                travel = new DriveTask(found.getX() + 0.5, found.getZ() + 0.5);
            }
            walker = new Walker(cell -> cell.distance(aim) <= CLOSE, aim);
            return null;
        }
        if (player.isPassenger()) {
            return ToolResult.ok(where);
        }
        Walker.State walked = walker.tick(player);
        if (walked != Walker.State.MOVING && dig) {
            digging = new MineTask(player.level().getBlockState(found).getBlock(), 1, found);
            return null;
        }
        return switch (walked) {
            case MOVING -> null;
            case ARRIVED -> ToolResult.ok(where);
            case FAILED -> ToolResult.ok(where + ", but there is no open way up to it");
        };
    }

    private Optional<BlockPos> look(AiPlayer player) {
        return creature == null ? block(player) : creature(player);
    }

    private Optional<BlockPos> creature(AiPlayer player) {
        return player.level().getEntities(player, player.getBoundingBox().inflate(chunks * 16),
                        entity -> entity.getType() == creature && entity.isAlive()).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr)).map(Entity::blockPosition);
    }

    Optional<BlockPos> seen(AiPlayer player) {
        return block(player);
    }

    private Optional<BlockPos> block(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos best = null;
        for (int cx = (origin.getX() >> 4) - chunks; cx <= (origin.getX() >> 4) + chunks; cx++) {
            for (int cz = (origin.getZ() >> 4) - chunks; cz <= (origin.getZ() >> 4) + chunks; cz++) {
                LevelChunk chunk = player.level().getChunkSource().getChunkNow(cx, cz);
                if (chunk != null) {
                    best = nearest(chunk, origin, best);
                }
            }
        }
        return Optional.ofNullable(best);
    }

    private BlockPos nearest(LevelChunk chunk, BlockPos origin, BlockPos best) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            LevelChunkSection section = sections[index];
            if (!section.maybeHas(state -> blocks.contains(state.getBlock()))) {
                continue;
            }
            int bottom = chunk.getSectionYFromSectionIndex(index) << 4;
            for (int cell = 0; cell < 4096; cell++) {
                int x = cell & 15;
                int z = cell >> 4 & 15;
                int y = cell >> 8;
                if (blocks.contains(section.getBlockState(x, y, z).getBlock())) {
                    BlockPos pos = new BlockPos(chunk.getPos().getMinBlockX() + x, bottom + y,
                            chunk.getPos().getMinBlockZ() + z);
                    if (best == null || pos.distSqr(origin) < best.distSqr(origin)) {
                        best = pos;
                    }
                }
            }
        }
        return best;
    }
}
