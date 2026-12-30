package com.fhfelipefh.testmcp.client.companion;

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

    private static final int STEP = 80;
    private static final int CHUNKS = 4;
    private static final int LOOK = 40;
    private static final int LEG_TICKS = 900;
    private static final int LOST_LEGS = 8;
    private static final double CLOSE = 3.0;
    private static final double NEARBY = 8.0;

    private final String name;
    private final Set<Block> blocks = new HashSet<>();
    private final EntityType<?> creature;
    private final int radius;

    private List<Cell> waypoints;
    private Cell start;
    private Walker walker;
    private BlockPos found;
    private int leg;
    private int ticks;
    private int legTicks;
    private int lost;

    public SearchTask(String target, int radius) {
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

    @Override
    public void resume() {
        walker = null;
    }

    @Override
    public String describe() {
        return found == null ? "searching for " + name + ", " + leg + " of "
                + (waypoints == null ? 0 : waypoints.size()) + " places visited"
                : "walking to the " + name + " at " + found.toShortString();
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (waypoints == null) {
            start = Walker.cell(player);
            waypoints = Spiral.waypoints(start, STEP, radius);
        }
        if (found == null) {
            if (ticks % LOOK == 0) {
                found = look(player).orElse(null);
                if (found != null) {
                    walker = null;
                }
            }
            ticks++;
        }
        return found == null ? wander(player) : approach(player);
    }

    private ToolResult wander(AiPlayer player) {
        if (leg >= waypoints.size() || lost >= LOST_LEGS) {
            return ToolResult.fail("No " + name + " seen within " + radius + " blocks of " + start
                    + (lost >= LOST_LEGS ? ", and there is no way further" : ""));
        }
        Cell next = waypoints.get(leg);
        if (walker == null) {
            walker = new Walker(cell -> Math.hypot(cell.x() - next.x(), cell.z() - next.z()) <= NEARBY,
                    new Cell(next.x(), Walker.cell(player).y(), next.z()));
        }
        Walker.State state = walker.tick(player);
        if (state != Walker.State.MOVING || ++legTicks >= LEG_TICKS) {
            lost = state == Walker.State.ARRIVED ? 0 : lost + 1;
            walker = null;
            leg++;
            legTicks = 0;
        }
        return null;
    }

    private ToolResult approach(AiPlayer player) {
        String where = "Found " + name + " at " + found.toShortString() + ", "
                + Math.round(Math.hypot(found.getX() - start.x(), found.getZ() - start.z())) + " blocks from " + start;
        if (walker == null) {
            walker = new Walker(cell -> cell.distance(new Cell(found.getX(), found.getY(), found.getZ())) <= CLOSE,
                    new Cell(found.getX(), found.getY(), found.getZ()));
        }
        return switch (walker.tick(player)) {
            case MOVING -> null;
            case ARRIVED -> ToolResult.ok(where);
            case FAILED -> ToolResult.ok(where + ", but there is no open way up to it");
        };
    }

    private Optional<BlockPos> look(AiPlayer player) {
        return creature == null ? block(player) : creature(player);
    }

    private Optional<BlockPos> creature(AiPlayer player) {
        return player.level().getEntities(player, player.getBoundingBox().inflate(CHUNKS * 16),
                        entity -> entity.getType() == creature && entity.isAlive()).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr)).map(Entity::blockPosition);
    }

    private Optional<BlockPos> block(AiPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos best = null;
        for (int cx = (origin.getX() >> 4) - CHUNKS; cx <= (origin.getX() >> 4) + CHUNKS; cx++) {
            for (int cz = (origin.getZ() >> 4) - CHUNKS; cz <= (origin.getZ() >> 4) + CHUNKS; cz++) {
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
