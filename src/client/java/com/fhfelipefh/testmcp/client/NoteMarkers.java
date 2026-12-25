package com.fhfelipefh.testmcp.client;

import com.fhfelipefh.testmcp.memory.NoteStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;

public final class NoteMarkers {

    private static final DustParticleOptions MARKER = new DustParticleOptions(0x2EE6A6, 1.2F);
    private static final int PERIOD_TICKS = 10;
    private static final double VISIBLE_SQUARED = 48 * 48;
    private static final double NEAR_SQUARED = 4 * 4;
    private static final int MAX_SHOWN = 80;

    private final NoteStore notes;
    private int ticks;
    private String announced = "";

    NoteMarkers(NoteStore notes) {
        this.notes = notes;
    }

    public static String worldId(Minecraft minecraft) {
        if (minecraft.getSingleplayerServer() != null) {
            return minecraft.getSingleplayerServer().getWorldData().getLevelName();
        }
        ServerData server = minecraft.getCurrentServer();
        return server == null ? "multiplayer" : server.ip;
    }

    public static String dimensionId(Minecraft minecraft) {
        return minecraft.level.dimension().identifier().toString();
    }

    void tick(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null || ++ticks % PERIOD_TICKS != 0) {
            return;
        }
        String dimension = dimensionId(minecraft);
        String near = "";
        for (NoteStore.Note note : notes.forWorld(worldId(minecraft))) {
            if (!note.in(dimension)) {
                continue;
            }
            int[] at = note.coordinates();
            double distance = minecraft.player.distanceToSqr(at[0] + 0.5, at[1], at[2] + 0.5);
            if (distance > VISIBLE_SQUARED) {
                continue;
            }
            for (int step = 0; step < 4; step++) {
                minecraft.level.addParticle(MARKER, at[0] + 0.5, at[1] + 1.2 + step * 0.35, at[2] + 0.5, 0, 0, 0);
            }
            if (distance <= NEAR_SQUARED) {
                near = note.id();
                if (!near.equals(announced)) {
                    String text = note.text();
                    minecraft.player.sendOverlayMessage(Component.translatable("testmcp.note.nearby",
                            text.substring(0, Math.min(text.length(), MAX_SHOWN))));
                }
            }
        }
        announced = near;
    }
}
