package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.blueprint.Schematic;
import com.fhfelipefh.testmcp.blueprint.SchematicFiles;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class Survey {

    private static final int EXAMPLES = 6;

    private Survey() {
    }

    public static String check(ServerLevel level, Site site) {
        List<String> wrong = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        List<String> extra = new ArrayList<>();
        List<String> turned = new ArrayList<>();
        Schematic schematic = site.schematic();
        boolean[] expected = new boolean[schematic.sizeX() * schematic.sizeY() * schematic.sizeZ()];
        int total = 0;
        int right = 0;
        for (BuildTask.Placement placement : site.placements()) {
            total++;
            BlockState found = level.getBlockState(placement.pos());
            BlockPos local = placement.pos().subtract(site.corner());
            expected[index(schematic, local.getX(), local.getY(), local.getZ())] = true;
            if (found.is(placement.block())) {
                right++;
                if (!Placing.matches(placement.state(), found)) {
                    turned.add(BlockStateParser.serialize(found) + " instead of "
                            + BlockStateParser.serialize(placement.state()) + " at " + placement.pos().toShortString());
                }
            } else if (found.isAir()) {
                missing.add(describe(placement.pos(), placement.state()));
            } else {
                wrong.add(describe(placement.pos(), found));
            }
        }
        List<String> details = new ArrayList<>();
        for (Schematic.Voxel voxel : schematic.voxels()) {
            expected[index(schematic, voxel.x(), voxel.y(), voxel.z())] = true;
            BlockPos pos = site.position(voxel);
            Blueprints.state(voxel.state()).filter(state -> Decorating.unfilled(level, pos, state))
                    .ifPresent(state -> details.add("no fluid at " + pos.toShortString()));
            Blueprints.state(voxel.state()).map(site::turned)
                    .filter(state -> level.getBlockState(pos).is(state.getBlock()))
                    .ifPresent(state -> {
                        if (Decorating.plain(level, pos, voxel.decoration())) {
                            details.add("text, pattern or contents at " + pos.toShortString());
                        }
                        if (Decorating.dry(level, pos, state)) {
                            details.add("no water at " + pos.toShortString());
                        }
                    });
        }
        details.addAll(Displaying.missing(level, site));
        for (int x = 0; x < schematic.sizeX(); x++) {
            for (int y = 0; y < schematic.sizeY(); y++) {
                for (int z = 0; z < schematic.sizeZ(); z++) {
                    BlockPos pos = site.corner().offset(x, y, z);
                    if (!expected[index(schematic, x, y, z)] && !level.getBlockState(pos).isAir()) {
                        extra.add(describe(pos, level.getBlockState(pos)));
                    }
                }
            }
        }
        return site.name() + " at " + site.corner().toShortString() + ": " + right + " of " + total + " right"
                + summary("missing", missing) + summary("wrong", wrong) + summary("extra", extra)
                + summary("turned", turned) + summary("details", details);
    }

    static int right(ServerLevel level, Site site) {
        return (int) site.placements().stream()
                .filter(placement -> Placing.matches(placement.state(), level.getBlockState(placement.pos())))
                .count();
    }

    private static int index(Schematic schematic, int x, int y, int z) {
        return (y * schematic.sizeZ() + z) * schematic.sizeX() + x;
    }

    private static String describe(BlockPos pos, BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " at " + pos.toShortString();
    }

    private static String summary(String label, List<String> found) {
        return found.isEmpty() ? "" : ". " + label + " " + found.size() + ": "
                + String.join("; ", found.stream().limit(EXAMPLES).toList());
    }

    public static String export(ServerLevel level, BlockPos from, BlockPos to, Path file, String author)
            throws IOException {
        BlockPos low = BlockPos.min(from, to);
        BlockPos high = BlockPos.max(from, to);
        long area = (high.getX() - low.getX() + 1L) * (high.getZ() - low.getZ() + 1L);
        long volume = area * (high.getY() - low.getY() + 1L);
        if (volume > Schematic.MAX_VOLUME) {
            throw new IOException("Area too large");
        }
        List<Schematic.Voxel> voxels = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
            if (!level.hasChunkAt(pos)) {
                throw new IOException("Area not loaded");
            }
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                if (voxels.size() >= Schematic.MAX_BLOCKS) {
                    throw new IOException("More than " + Schematic.MAX_BLOCKS + " blocks");
                }
                voxels.add(new Schematic.Voxel(pos.getX(), pos.getY(), pos.getZ(),
                        BlockStateParser.serialize(state), Decorating.read(level, pos)));
            }
        }
        Schematic schematic = SchematicFiles.normalized(author, voxels, Displaying.read(level, low, high));
        Files.createDirectories(file.getParent());
        String name = file.getFileName().toString().replace(".litematic", "");
        try (OutputStream output = Files.newOutputStream(file)) {
            SchematicFiles.writeLitematic(output, schematic, name,
                    SharedConstants.getCurrentVersion().dataVersion().version(), System.currentTimeMillis());
        }
        return "Exported " + schematic.voxels().size() + " blocks, " + schematic.size() + ", to " + file.getFileName();
    }
}
