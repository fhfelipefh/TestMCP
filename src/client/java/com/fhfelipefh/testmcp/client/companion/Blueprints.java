package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.blueprint.Schematic;
import com.fhfelipefh.testmcp.blueprint.SchematicFiles;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

public record Blueprints(Path folder) {

    public record Loaded(String name, Schematic schematic) {
    }

    public List<String> names() throws IOException {
        Files.createDirectories(folder);
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString())
                    .filter(name -> SchematicFiles.EXTENSIONS.stream().anyMatch(name::endsWith)).sorted().toList();
        }
    }

    public Optional<String> find(String wanted) throws IOException {
        String word = simple(wanted);
        return names().stream().filter(name -> simple(name).equals(word)
                || simple(name.substring(0, name.lastIndexOf('.'))).equals(word)).findFirst();
    }

    public Path target(String name) {
        if (!name.matches("[A-Za-z0-9_-]{1,40}")) {
            throw new IllegalArgumentException("Use letters, numbers, - or _ for the name");
        }
        return folder.resolve(name + ".litematic");
    }

    private static String simple(String name) {
        return name.toLowerCase().replace('_', ' ').trim();
    }

    public Loaded load(String wanted) {
        try {
            String name = find(wanted).orElseThrow(() -> new IllegalArgumentException(
                    "No blueprint " + wanted + " in " + folder));
            try (InputStream input = Files.newInputStream(folder.resolve(name))) {
                return new Loaded(name, SchematicFiles.read(input, name));
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException(exception.getMessage());
        }
    }

    public static Optional<BlockState> state(String text) {
        try {
            return Optional.of(BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState());
        } catch (CommandSyntaxException exception) {
            return Optional.empty();
        }
    }

    public static boolean secondHalf(BlockState state) {
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
                || state.hasProperty(BlockStateProperties.BED_PART)
                && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD;
    }

    public static int cost(BlockState state) {
        if (secondHalf(state) || state.getBlock().asItem().getDefaultInstance().isEmpty()) {
            return 0;
        }
        return state.hasProperty(BlockStateProperties.SLAB_TYPE)
                && state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE ? 2 : 1;
    }

    public static Map<String, Integer> materials(Schematic schematic) {
        Map<String, Integer> materials = new TreeMap<>();
        for (Schematic.Voxel voxel : schematic.voxels()) {
            state(voxel.state()).ifPresent(state -> {
                if (cost(state) > 0) {
                    Item item = state.getBlock().asItem();
                    materials.merge(Items.id(item), cost(state), Integer::sum);
                }
            });
        }
        return materials;
    }

    public static List<String> unknown(Schematic schematic) {
        List<String> unknown = new ArrayList<>();
        schematic.blockCounts().forEach((block, count) -> {
            if (state(block).isEmpty()) {
                unknown.add(block + " x" + count);
            }
        });
        return unknown;
    }
}
