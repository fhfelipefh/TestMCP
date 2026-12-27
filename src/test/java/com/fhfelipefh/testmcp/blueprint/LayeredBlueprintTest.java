package com.fhfelipefh.testmcp.blueprint;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LayeredBlueprintTest {

    @Test
    void layersGoFromTheGroundUpAndDotsAreAir() {
        JsonObject palette = JsonParser.parseString("{'s':'stone','g':'minecraft:glass'}").getAsJsonObject();
        JsonArray layers = JsonParser.parseString("[['ss','s.'],['.g']]").getAsJsonArray();
        Schematic schematic = LayeredBlueprint.parse("ai", palette, layers);
        assertEquals("2x2x2", schematic.size());
        assertEquals(4, schematic.voxels().size());
        assertEquals(new Schematic.Voxel(1, 1, 0, "minecraft:glass"), schematic.voxels().getLast());
        assertThrows(IllegalArgumentException.class, () -> LayeredBlueprint.parse("ai", new JsonObject(), layers));
    }

    @Test
    void onlyImagesOfTheFolderAreRead(@TempDir Path folder) throws IOException {
        ImageIO.write(new BufferedImage(2000, 10, BufferedImage.TYPE_INT_RGB), "png",
                folder.resolve("house.png").toFile());
        ReferenceImages images = new ReferenceImages(folder);
        assertEquals(List.of("house.png"), images.names());
        assertEquals("iVBOR", images.png("house.png").substring(0, 5));
        assertThrows(IOException.class, () -> images.png("../house.png"));
    }
}
