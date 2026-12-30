package com.fhfelipefh.testmcp.blueprint;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BannerShapesTest {

    private static final Map<String, Integer> COLORS = Map.of("black", 0x1d1d21, "white", 0xf9fffe, "red", 0xb02e26);
    private static final Map<String, Integer> PLENTY = Map.of("black", 6, "white", 6, "red", 6);
    private static final List<BannerArt.Mask> MASKS = List.of(
            mask("minecraft:circle", (x, y) -> Math.hypot(x - 10, y - 20) <= 6),
            mask("minecraft:rhombus", (x, y) -> Math.abs(x - 10) / 8 + Math.abs(y - 20) / 14 <= 1),
            mask("minecraft:stripe_top", (x, y) -> y < 13),
            mask("minecraft:stripe_bottom", (x, y) -> y > 27));

    private static BannerArt.Mask mask(String pattern, BiPredicate<Double, Double> inside) {
        float[] alpha = new float[BannerArt.WIDTH * BannerArt.HEIGHT];
        for (int index = 0; index < alpha.length; index++) {
            alpha[index] = inside.test(index % BannerArt.WIDTH + 0.5, index / BannerArt.WIDTH + 0.5) ? 1 : 0;
        }
        return new BannerArt.Mask(pattern, alpha);
    }

    private static BufferedImage picture(int background, int ink, BiPredicate<Integer, Integer> inside) {
        BufferedImage image = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                image.setRGB(x, y, inside.test(x, y) ? ink : background);
            }
        }
        return image;
    }

    private static BannerArt.Design solve(BufferedImage image) {
        return BannerShapes.solve(image, COLORS, COLORS.keySet(), PLENTY, MASKS, 6);
    }

    @Test
    void aDiscInAWidePictureBecomesTheCirclePattern() {
        BannerArt.Design design = solve(picture(0xffffff, 0xbc002d, (x, y) -> Math.hypot(x - 60, y - 40) <= 24));
        assertEquals("white", design.base());
        assertEquals(List.of(new Decoration.Layer("minecraft:circle", "red")), design.layers());
    }

    @Test
    void theShapeChoosesThePattern() {
        BannerArt.Design design = solve(picture(0x000000, 0xffffff,
                (x, y) -> Math.abs(x - 60) / 50.0 + Math.abs(y - 40) / 28.0 <= 1));
        assertEquals("black", design.base());
        assertEquals(List.of(new Decoration.Layer("minecraft:rhombus", "white")), design.layers());
    }

    @Test
    void aPlainPictureNeedsNoLayers() {
        assertEquals(List.of(), solve(picture(0xbc002d, 0xbc002d, (x, y) -> false)).layers());
    }
}
