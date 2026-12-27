package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import java.util.List;
import com.fhfelipefh.testmcp.blueprint.Anchor;
import com.fhfelipefh.testmcp.trigger.PlaceStore;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

import java.util.Map;
import java.util.function.Consumer;

public class Construction {

    private static final int PREVIEW_EVERY = 10;
    private static final int PREVIEW_TICKS = 1200;

    private final Companion companion;
    private final Consumer<Component> chat;
    private Site pending;
    private ServerLevel pendingLevel;
    private int previewLeft;

    public Construction(Companion companion, Consumer<Component> chat) {
        this.companion = companion;
        this.chat = chat;
        ServerTickEvents.END_SERVER_TICK.register(server -> preview());
    }

    public boolean waiting() {
        return pending != null && previewLeft > 0;
    }

    public void discard() {
        pending = null;
    }

    public Component prepare(MinecraftServer server, Blueprints.Loaded loaded, Anchor anchor,
                             Map<String, PlaceStore.Place> places, Integer quarters, boolean level) {
        ToolResult joined = companion.spawn(server);
        if (joined.error()) {
            return Component.literal(joined.text());
        }
        ServerPlayer owner = Companion.owner(server);
        Site site = Site.at(loaded, owner, anchor, places, quarters, level);
        if (!level) {
            return begin(site);
        }
        Site.Earthwork earthwork = site.earthwork(owner.level());
        if (!earthwork.protectedBlocks().isEmpty()) {
            return Component.translatable("testmcp.blueprint.protected",
                    String.join("; ", earthwork.protectedBlocks().stream().limit(5).toList()));
        }
        pending = site;
        pendingLevel = owner.level();
        previewLeft = PREVIEW_TICKS;
        return Component.translatable("testmcp.blueprint.preview", site.name(), site.schematic().size(),
                site.corner().toShortString(), earthwork.cut().size(), earthwork.fill().size());
    }

    public Component confirm() {
        Site site = pending;
        pending = null;
        if (site == null || previewLeft <= 0) {
            return Component.translatable("testmcp.blueprint.nothing");
        }
        return begin(site);
    }

    private Component begin(Site site) {
        Task build = new BuildTask(site.placements(), false);
        Task task = site.level() ? new SequenceTask(List.of(site.leveling(
                site.earthwork(companion.player().level())), build)) : build;
        companion.start(task).thenAccept(result -> chat.accept(Component.literal(result.text())));
        return Component.translatable("testmcp.blueprint.started", site.name(), site.corner().toShortString());
    }

    private void preview() {
        if (pending == null || --previewLeft <= 0 || previewLeft % PREVIEW_EVERY != 0) {
            return;
        }
        BlockPos corner = pending.corner();
        int width = pending.schematic().sizeX();
        int depth = pending.schematic().sizeZ();
        for (int x = 0; x <= width; x++) {
            mark(corner.getX() + x, corner.getY(), corner.getZ());
            mark(corner.getX() + x, corner.getY(), corner.getZ() + depth);
        }
        for (int z = 0; z <= depth; z++) {
            mark(corner.getX(), corner.getY(), corner.getZ() + z);
            mark(corner.getX() + width, corner.getY(), corner.getZ() + z);
        }
        for (int y = 0; y <= pending.schematic().sizeY(); y++) {
            mark(corner.getX(), corner.getY() + y, corner.getZ());
            mark(corner.getX() + width, corner.getY() + y, corner.getZ() + depth);
        }
    }

    private void mark(double x, double y, double z) {
        pendingLevel.sendParticles(ParticleTypes.END_ROD, x, y + 0.1, z, 1, 0, 0, 0, 0);
    }
}
