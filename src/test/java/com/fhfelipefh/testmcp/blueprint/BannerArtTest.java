package com.fhfelipefh.testmcp.blueprint;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BannerArtTest {

    private static final Map<String, Integer> COLORS = Map.of("black", 0x000000, "white", 0xffffff, "red", 0xff0000);
    private static final Map<String, Integer> PLENTY = Map.of("black", 6, "white", 6, "red", 6);

    private static BannerArt.Mask rows(String pattern, int from, int to) {
        float[] alpha = new float[BannerArt.WIDTH * BannerArt.HEIGHT];
        for (int index = from * BannerArt.WIDTH; index < to * BannerArt.WIDTH; index++) {
            alpha[index] = 1;
        }
        return new BannerArt.Mask(pattern, alpha);
    }

    private static final List<BannerArt.Mask> MASKS = List.of(rows("top", 0, 10), rows("middle", 15, 25),
            rows("bottom", 30, 40));

    private static int[] drawing(String palette, String... lines) {
        return BannerArt.drawing(JsonParser.parseString(palette).getAsJsonObject(),
                JsonParser.parseString("[\"" + String.join("\",\"", lines) + "\"]").getAsJsonArray(), COLORS);
    }

    @Test
    void findsTheLayersThatReproduceTheDrawing() {
        int[] target = drawing("{\"k\":\"black\",\"w\":\"white\",\"r\":\"red\"}", "w", "w", "k", "r",
                "r", "k", "k", "k");
        BannerArt.Design design = BannerArt.solve(target, COLORS, COLORS.keySet(), PLENTY, MASKS, 6);
        assertEquals("black", design.base());
        assertEquals(List.of("middle", "top"), design.layers().stream().map(Decoration.Layer::pattern).sorted()
                .toList());
    }

    @Test
    void aPlainDrawingNeedsNoLayers() {
        BannerArt.Design design = BannerArt.solve(drawing("{\"r\":\"red\"}", "r"), COLORS, COLORS.keySet(),
                PLENTY, MASKS, 6);
        assertEquals("red", design.base());
        assertEquals(List.of(), design.layers());
    }

    @Test
    void onlyTheDyesAtHandAreUsed() {
        int[] target = drawing("{\"k\":\"black\",\"w\":\"white\"}", "w", "k", "k", "w");
        BannerArt.Design design = BannerArt.solve(target, COLORS, Set.of("black"), Map.of("white", 1), MASKS, 6);
        assertEquals(1, design.layers().size());
    }

    @Test
    void aPictureKeepsItsShapeAndFillsTheRestWithItsCornerColour() {
        BufferedImage square = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
        square.setRGB(10, 10, 0xff0000);
        int[] pixels = BannerArt.picture(square);
        assertEquals(0xff0000, pixels[20 * BannerArt.WIDTH + 10]);
        assertEquals(0, pixels[0]);
    }

    @Test
    void namedPatternsArePaintedInOrder() {
        List<BannerArt.Mask> masks = List.of(rows("minecraft:stripe_top", 0, 10));
        BannerArt.Design design = BannerArt.composed("black", List.of("white stripe_top"), COLORS, masks);
        assertEquals(BannerArt.dyed(0xffffff), design.pixels()[0]);
        assertEquals(0, design.pixels()[20 * BannerArt.WIDTH]);
        assertThrows(IllegalArgumentException.class,
                () -> BannerArt.composed("black", List.of("white barrel"), COLORS, masks));
    }

    @Test
    void unknownColoursAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> drawing("{\"x\":\"gold\"}", "x"));
    }
}
