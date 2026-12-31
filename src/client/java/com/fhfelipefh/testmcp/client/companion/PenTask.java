package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import java.util.List;
import net.minecraft.core.BlockPos;

public class PenTask implements Task {

    private final int width;
    private final int depth;
    private final String name;
    private final ChestMemory memory;
    private final PlaceStore places;
    private Task steps;

    public PenTask(int width, int depth, String name, ChestMemory memory, PlaceStore places) {
        this.width = width;
        this.depth = depth;
        this.name = name;
        this.memory = memory;
        this.places = places;
    }

    @Override
    public String describe() {
        return "building a pen, " + (steps == null ? "starting" : steps.describe());
    }

    @Override
    public void resume() {
        if (steps != null) {
            steps.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (steps == null) {
            BlockPos here = player.blockPosition();
            Paddock pen = new Paddock(here.getX() - width / 2, here.getY(), here.getZ() - depth / 2,
                    here.getX() - width / 2 + width - 1, here.getZ() - depth / 2 + depth - 1);
            String world = player.level().getServer().getWorldData().getLevelName();
            places.put(world, name, new PlaceStore.Place(pen.minX(), pen.y(), pen.minZ()));
            places.put(world, name + " end", new PlaceStore.Place(pen.maxX(), pen.y(), pen.maxZ()));
            String fence = Items.wood(player) + "_fence";
            steps = new SequenceTask(List.of(new MakeTask(fence, 2 * (width + depth) + 2, memory, places),
                    new MakeTask(fence + "_gate", 2, memory, places),
                    new LevelTask(new BlockPos(pen.minX() - 2, pen.y(), pen.minZ() - 2),
                            new BlockPos(pen.maxX() + 2, pen.y(), pen.maxZ() + 3)),
                    new FenceTask(pen)));
        }
        return steps.tick(player);
    }
}
