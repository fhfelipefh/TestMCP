package com.fhfelipefh.testmcp.blueprint;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class LayeredBlueprint {

    private static final int MAX_SIDE = 96;

    private LayeredBlueprint() {
    }

    public static Schematic parse(String author, JsonObject palette, JsonArray layers) {
        if (layers.isEmpty() || layers.size() > MAX_SIDE) {
            throw new IllegalArgumentException("Give between 1 and " + MAX_SIDE + " layers");
        }
        List<Schematic.Voxel> voxels = new ArrayList<>();
        for (int y = 0; y < layers.size(); y++) {
            JsonArray rows = layers.get(y).getAsJsonArray();
            if (rows.size() > MAX_SIDE) {
                throw new IllegalArgumentException("A layer has at most " + MAX_SIDE + " rows");
            }
            for (int z = 0; z < rows.size(); z++) {
                String row = rows.get(z).getAsString();
                if (row.length() > MAX_SIDE) {
                    throw new IllegalArgumentException("A row has at most " + MAX_SIDE + " characters");
                }
                for (int x = 0; x < row.length(); x++) {
                    String key = String.valueOf(row.charAt(x));
                    if (key.equals(".") || key.equals(" ")) {
                        continue;
                    }
                    if (!palette.has(key)) {
                        throw new IllegalArgumentException("No block for " + key + " in the palette");
                    }
                    String state = palette.get(key).getAsString();
                    voxels.add(new Schematic.Voxel(x, y, z, state.contains(":") ? state : "minecraft:" + state));
                }
            }
        }
        try {
            return SchematicFiles.normalized(author, voxels);
        } catch (IOException exception) {
            throw new IllegalArgumentException(exception.getMessage());
        }
    }
}
