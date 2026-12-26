package com.fhfelipefh.testmcp.client.control;

import com.fhfelipefh.testmcp.client.companion.LevelTerrain;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.path.PathFinder;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

final class Route {

    private static final int REPLAN_TICKS = 40;

    private final double x;
    private final double z;
    private List<Cell> cells;
    private int index;
    private int age;

    Route(double x, double z) {
        this.x = x;
        this.z = z;
    }

    Vec3 next(Level level, LocalPlayer player) {
        Cell here = new Cell((int) Math.floor(player.getX()), (int) Math.floor(player.getY() + 0.2),
                (int) Math.floor(player.getZ()));
        if (cells == null || index >= cells.size() || age++ > REPLAN_TICKS) {
            Cell aim = new Cell((int) Math.floor(x), here.y(), (int) Math.floor(z));
            PathFinder.Path path = PathFinder.find(new LevelTerrain(level), here,
                    cell -> cell.x() == aim.x() && cell.z() == aim.z(), aim, PathFinder.DEFAULT_NODES);
            cells = path.cells();
            index = 0;
            age = 0;
            if (!path.reached() && cells.size() <= 1) {
                return null;
            }
        }
        Cell next = cells.get(index);
        if (Math.hypot(next.x() + 0.5 - player.getX(), next.z() + 0.5 - player.getZ()) < 0.35
                && Math.abs(next.y() - player.getY()) < 1.1) {
            index++;
            if (index >= cells.size()) {
                return new Vec3(x, player.getY(), z);
            }
            next = cells.get(index);
        }
        return new Vec3(next.x() + 0.5, next.y(), next.z() + 0.5);
    }
}
