package com.fhfelipefh.testmcp.client.companion;

import java.util.function.IntBinaryOperator;
import java.util.stream.IntStream;
import java.util.Comparator;
import com.fhfelipefh.testmcp.blueprint.Houses;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import com.fhfelipefh.testmcp.blueprint.StructureScan;
import java.nio.file.Files;
import java.io.OutputStream;
import net.minecraft.SharedConstants;
import com.fhfelipefh.testmcp.blueprint.SchematicFiles;
import com.fhfelipefh.testmcp.blueprint.Schematic;
import java.io.IOException;
import java.util.Optional;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import com.fhfelipefh.testmcp.blueprint.BuildJobs;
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
    private final ChestMemory memory;
    private final BuildJobs jobs;
    private Site pending;
    private ServerLevel pendingLevel;
    private int previewLeft;

    public Construction(Companion companion, ChestMemory memory, BuildJobs jobs, Consumer<Component> chat) {
        this.companion = companion;
        this.memory = memory;
        this.jobs = jobs;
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
        String world = companion.player().level().getServer().getWorldData().getLevelName();
        BuildJobs.Job record = new BuildJobs.Job(site.name(), site.corner().getX(), site.corner().getY(),
                site.corner().getZ(), site.quarters());
        jobs.put(world, record);
        jobs.put(world + BuildJobs.LAST + site.name(), record);
        Task build = new BlueprintTask(site, memory, companion.triggers().places(),
                percent -> chat.accept(Component.translatable("testmcp.blueprint.progress", site.name(), percent)),
                () -> jobs.remove(world));
        Task task = site.level() ? new SequenceTask(List.of(site.leveling(
                site.earthwork(companion.player().level())), build)) : build;
        companion.start(task).thenAccept(result -> chat.accept(Component.literal(result.text())));
        return Component.translatable("testmcp.blueprint.started", site.name(), site.corner().toShortString());
    }

    public Component resume(MinecraftServer server, Blueprints blueprints) {
        Optional<BuildJobs.Job> job = jobs.get(server.getWorldData().getLevelName());
        if (job.isEmpty()) {
            return Component.translatable("testmcp.blueprint.nothing");
        }
        ToolResult joined = companion.spawn(server);
        if (joined.error()) {
            return Component.literal(joined.text());
        }
        BuildJobs.Job saved = job.get();
        return begin(Site.restore(blueprints.load(saved.name()),
                new BlockPos(saved.x(), saved.y(), saved.z()), saved.quarters(), false));
    }

    public String check(MinecraftServer server, Blueprints blueprints, String name, Optional<Anchor> anchor,
                        Map<String, PlaceStore.Place> places) {
        ServerPlayer owner = Companion.owner(server);
        Blueprints.Loaded loaded = blueprints.load(name);
        String world = owner.level().getServer().getWorldData().getLevelName();
        Site site = anchor.map(where -> IntStream.range(0, 4)
                        .mapToObj(turn -> Site.at(loaded, owner, where, places, turn, false))
                        .max(Comparator.comparingInt(candidate -> Survey.right(owner.level(), candidate)))
                        .orElseThrow())
                .orElseGet(() -> jobs.get(world + BuildJobs.LAST + loaded.name())
                        .map(saved -> Site.restore(loaded, new BlockPos(saved.x(), saved.y(), saved.z()),
                                saved.quarters(), false))
                        .orElseThrow(() -> new IllegalArgumentException("Say where " + loaded.name() + " was built")));
        return Survey.check(owner.level(), site);
    }

    public String export(MinecraftServer server, Blueprints blueprints, String name, BlockPos from, BlockPos to) {
        ServerPlayer owner = Companion.owner(server);
        try {
            return Survey.export(owner.level(), from, to, blueprints.target(name), owner.getName().getString());
        } catch (IOException exception) {
            throw new IllegalArgumentException(exception.getMessage());
        }
    }

    public record Captured(String file, Component message) {
    }

    public Captured capture(MinecraftServer server, Blueprints blueprints, String said, boolean replace) {
        ServerPlayer owner = Companion.owner(server);
        ServerLevel level = owner.level();
        BlockPos here = owner.blockPosition();
        List<Schematic.Voxel> voxels = StructureScan.around((x, y, z) -> {
            BlockPos pos = new BlockPos(x, y, z);
            return level.hasChunkAt(pos) ? BlockStateParser.serialize(level.getBlockState(pos)) : "minecraft:air";
        }, here.getX(), here.getY(), here.getZ());
        List<Schematic.Voxel> decorated = voxels.stream()
                .map(voxel -> voxel.with(Decorating.read(level, new BlockPos(voxel.x(), voxel.y(), voxel.z()))))
                .toList();
        try {
            List<String> files = blueprints.names();
            String name = Houses.file(said, files);
            String label = name.substring(Houses.PREFIX.length());
            if (!replace && files.contains(name + ".litematic")) {
                throw new IllegalArgumentException(
                        Component.translatable("testmcp.house.exists", label).getString());
            }
            Schematic schematic = SchematicFiles.normalized(owner.getName().getString(), decorated,
                    Displaying.read(level, around(voxels, -1), around(voxels, 1)));
            save(blueprints, name, schematic);
            return new Captured(name + ".litematic", Component.translatable("testmcp.house.saved", label,
                    schematic.size(), schematic.voxels().size()));
        } catch (IOException exception) {
            throw new IllegalArgumentException(exception.getMessage());
        }
    }

    private static BlockPos around(List<Schematic.Voxel> voxels, int side) {
        IntBinaryOperator pick = side < 0 ? Math::min : Math::max;
        return new BlockPos(voxels.stream().mapToInt(Schematic.Voxel::x).reduce(pick).orElse(0) + side,
                voxels.stream().mapToInt(Schematic.Voxel::y).reduce(pick).orElse(0) + side,
                voxels.stream().mapToInt(Schematic.Voxel::z).reduce(pick).orElse(0) + side);
    }

    public Component houses(Blueprints blueprints) {
        try {
            List<String> names = Houses.names(blueprints.names());
            if (names.isEmpty()) {
                return Component.translatable("testmcp.house.none");
            }
            List<String> lines = names.stream().map(name -> {
                Schematic schematic = blueprints.load(Houses.PREFIX + name + ".litematic").schematic();
                return name + " (" + schematic.size() + ", " + schematic.voxels().size() + ")";
            }).toList();
            return Component.translatable("testmcp.house.list", names.size(), String.join("; ", lines));
        } catch (IOException exception) {
            throw new IllegalArgumentException(exception.getMessage());
        }
    }

    public Component deleteHouse(Blueprints blueprints, String name) {
        try {
            return Component.translatable(Houses.delete(blueprints.folder(), name)
                    ? "testmcp.house.deleted" : "testmcp.house.missing", name);
        } catch (IOException exception) {
            throw new IllegalArgumentException(exception.getMessage());
        }
    }

    public Component renameHouse(Blueprints blueprints, String from, String to) {
        try {
            return Houses.rename(blueprints.folder(), from, to)
                    ? Component.translatable("testmcp.house.renamed", from, to)
                    : Component.translatable("testmcp.house.kept", from, to);
        } catch (IOException exception) {
            throw new IllegalArgumentException(exception.getMessage());
        }
    }

    public String save(Blueprints blueprints, String name, Schematic schematic) {
        try (OutputStream output = Files.newOutputStream(blueprints.target(name))) {
            SchematicFiles.writeLitematic(output, schematic, name,
                    SharedConstants.getCurrentVersion().dataVersion().version(), System.currentTimeMillis());
        } catch (IOException exception) {
            throw new IllegalArgumentException(exception.getMessage());
        }
        List<String> unknown = Blueprints.unknown(schematic);
        return "Saved " + name + ": " + schematic.size() + ", materials " + Blueprints.materials(schematic)
                + (unknown.isEmpty() ? "" : ". Unknown blocks, fix them: " + unknown);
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
