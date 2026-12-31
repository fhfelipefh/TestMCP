package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.blueprint.Display;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.Blocks;
import java.util.TreeSet;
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

public record Blueprints(Path folder, Path schematics) {

    public record Loaded(String name, Schematic schematic) {
    }

    public List<String> names() throws IOException {
        Files.createDirectories(folder);
        TreeSet<String> names = new TreeSet<>();
        for (Path directory : List.of(folder, schematics)) {
            if (!Files.isDirectory(directory)) {
                continue;
            }
            try (Stream<Path> files = Files.list(directory)) {
                files.map(file -> file.getFileName().toString())
                        .filter(name -> SchematicFiles.EXTENSIONS.stream().anyMatch(name::endsWith))
                        .forEach(names::add);
            }
        }
        return List.copyOf(names);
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
            Path own = folder.resolve(name);
            try (InputStream input = Files.newInputStream(Files.exists(own) ? own : schematics.resolve(name))) {
                return new Loaded(name, SchematicFiles.read(input, name, LegacyBlocks::state));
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

    public static List<Item> items(BlockState state) {
        if (state.getBlock() instanceof FlowerPotBlock pot && pot.getPotted() != Blocks.AIR) {
            return List.of(Blocks.FLOWER_POT.asItem(), pot.getPotted().asItem());
        }
        return List.of(state.getBlock().asItem());
    }

    public static int cost(BlockState state) {
        if (secondHalf(state) || items(state).getFirst().getDefaultInstance().isEmpty()) {
            return 0;
        }
        return state.hasProperty(BlockStateProperties.SLAB_TYPE)
                && state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE ? 2 : Placing.stacked(state);
    }

    public static Map<String, Integer> materials(Schematic schematic) {
        Map<String, Integer> materials = new TreeMap<>();
        for (Display display : schematic.displays()) {
            materials.merge(display.kind(), 1, Integer::sum);
            display.items().stream().filter(item -> !item.isEmpty())
                    .forEach(item -> materials.merge(item, 1, Integer::sum));
        }
        for (Schematic.Voxel voxel : schematic.voxels()) {
            voxel.decoration().materials().forEach((item, count) -> materials.merge(item, count, Integer::sum));
            state(voxel.state()).ifPresent(state -> {
                Decorating.bucket(state).ifPresent(item -> materials.merge(Items.id(item), 1, Integer::sum));
                if (Decorating.soaked(state)) {
                    materials.merge("minecraft:water_bucket", 1, Integer::sum);
                }
                if (cost(state) > 0) {
                    items(state).forEach(item -> materials.merge(
                            Items.id(item), cost(state), Integer::sum));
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
