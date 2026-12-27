package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.path.Cell;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import com.fhfelipefh.testmcp.trigger.TriggerParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GuardTask implements Task {

    private static final double SIGHT = 16;
    private static final int LOOK_TICKS = 10;
    private static final int PAUSE_TICKS = 60;

    private record Post(String name, Cell cell) {
    }

    private final Map<String, PlaceStore.Place> places;
    private final List<Post> posts = new ArrayList<>();
    private int next;
    private Walker walker;
    private Task fight;
    private int pause;
    private int ticks;
    private int killed;

    public GuardTask(Map<String, PlaceStore.Place> places) {
        this.places = places;
    }

    @Override
    public String describe() {
        return "guarding, " + killed + " hostiles killed";
    }

    @Override
    public void resume() {
        walker = null;
        if (fight != null) {
            fight.resume();
        }
    }

    @Override
    public ToolResult tick(AiPlayer player) {
        if (posts.isEmpty()) {
            places.forEach((name, place) -> posts.add(new Post(name, new Cell(place.x(), place.y(), place.z()))));
            if (posts.isEmpty()) {
                posts.add(new Post("", new Cell(player.getBlockX(), player.getBlockY(), player.getBlockZ())));
            }
        }
        if (fight != null) {
            ToolResult result = fight.tick(player);
            if (result != null) {
                killed += result.error() ? 0 : 1;
                fight = null;
                walker = null;
            }
            return null;
        }
        if (++ticks % LOOK_TICKS == 0 && threatened(player)) {
            return null;
        }
        if (pause > 0) {
            pause--;
            return null;
        }
        Post post = posts.get(next);
        if (walker == null) {
            walker = new Walker(cell -> cell.distance(post.cell()) <= 2, post.cell());
        }
        if (walker.tick(player) != Walker.State.MOVING) {
            Walker.halt(player);
            walker = null;
            pause = PAUSE_TICKS;
            next = (next + 1) % posts.size();
        }
        return null;
    }

    private boolean threatened(AiPlayer player) {
        LivingEntity enemy = player.level().getEntitiesOfClass(LivingEntity.class,
                        player.getBoundingBox().inflate(SIGHT),
                        entity -> entity instanceof Enemy && entity.isAlive() && player.hasLineOfSight(entity))
                .stream().findFirst().orElse(null);
        if (enemy == null) {
            return false;
        }
        ServerPlayer owner = Companion.owner(player.level().getServer());
        if (owner != null) {
            owner.sendSystemMessage(Component.translatable("testmcp.guard.alert", enemy.getType().getDescription(),
                    enemy.blockPosition().toShortString()));
        }
        Walker.halt(player);
        fight = new HuntTask(TriggerParser.HOSTILE, 1);
        return true;
    }
}
