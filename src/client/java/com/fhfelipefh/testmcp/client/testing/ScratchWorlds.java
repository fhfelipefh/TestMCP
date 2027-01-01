package com.fhfelipefh.testmcp.client.testing;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

final class ScratchWorlds {

    static final String PREFIX = "testmcp-scratch-";
    private static final Logger LOGGER = LoggerFactory.getLogger("testmcp");

    private ScratchWorlds() {
    }

    static void leave(Minecraft minecraft) {
        minecraft.disconnectFromWorld(Component.translatable("testmcp.scenario.leaving"));
    }

    static void create(Minecraft minecraft, String name, long seed, boolean natural) {
        deleteOld(minecraft.getLevelSource());
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true,
                WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(seed, natural, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET)
                        .getOrThrow(natural ? WorldPresets.NORMAL : WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    private static void deleteOld(LevelStorageSource source) {
        Path base = source.getBaseDir();
        if (!Files.isDirectory(base)) {
            return;
        }
        List<String> old;
        try (Stream<Path> worlds = Files.list(base)) {
            old = worlds.map(path -> path.getFileName().toString()).filter(name -> name.startsWith(PREFIX)).toList();
        } catch (IOException exception) {
            LOGGER.warn("Could not list old scratch worlds", exception);
            return;
        }
        for (String name : old) {
            try (LevelStorageSource.LevelStorageAccess access = source.createAccess(name)) {
                access.deleteLevel();
            } catch (IOException exception) {
                LOGGER.warn("Could not delete scratch world {}", name, exception);
            }
        }
    }
}
