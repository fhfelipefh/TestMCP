package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.blueprint.BannerShapes;
import com.fhfelipefh.testmcp.blueprint.BannerArt;
import com.fhfelipefh.testmcp.blueprint.Decoration;
import com.fhfelipefh.testmcp.blueprint.Schematic;
import com.fhfelipefh.testmcp.trigger.ChestMemory;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BannerPattern;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class BannerStudio {

    public static final String PREFIX = "banner_";

    private static final int LOOM_LAYERS = 6;
    private static final int MAX_LAYERS = 16;

    public record Result(Schematic schematic, String report, String preview) {
    }

    private BannerStudio() {
    }

    public static Map<String, Integer> colors() {
        Map<String, Integer> colors = new LinkedHashMap<>();
        for (DyeColor color : DyeColor.values()) {
            colors.put(color.getName(), color.getTextureDiffuseColor() & 0xffffff);
        }
        return colors;
    }

    public static Result design(AiPlayer player, ChestMemory memory, int[] target, Optional<BufferedImage> picture,
                                int layers, boolean onlyOwned) throws IOException {
        boolean creative = player.gameMode.isCreative();
        Map<String, Integer> stock = new LinkedHashMap<>(Items.contents(player));
        Chests.known(player, memory).values().forEach(chest ->
                chest.forEach((item, count) -> stock.merge(item, count, Integer::sum)));
        Map<String, Integer> colors = colors();
        Map<String, Integer> dyes = new LinkedHashMap<>();
        colors.keySet().forEach(color -> dyes.put(color,
                creative || !onlyOwned ? MAX_LAYERS : stock.getOrDefault(Decoration.dye(color), 0)));
        Set<String> bases = colors.keySet().stream()
                .filter(color -> creative || !onlyOwned || stock.containsKey("minecraft:" + color + "_banner")
                        || stock.containsKey("minecraft:" + color + "_wool"))
                .collect(Collectors.toSet());
        if (bases.isEmpty()) {
            bases = colors.keySet();
        }
        List<String> without = new ArrayList<>();
        List<BannerArt.Mask> masks = new ArrayList<>();
        for (Holder.Reference<BannerPattern> pattern : patterns(player)) {
            Identifier id = pattern.key().identifier();
            Optional<Item> template = Decorating.patternItem(pattern);
            if (!creative && template.isPresent() && !stock.containsKey(Items.id(template.get()))) {
                without.add(id.getPath());
                continue;
            }
            masks.add(new BannerArt.Mask(id.toString(), alpha(pattern.value().assetId())));
        }
        int most = creative ? MAX_LAYERS : LOOM_LAYERS;
        int allowed = Math.clamp(layers, 0, most);
        Set<String> cloths = bases;
        BannerArt.Design design = picture
                .map(image -> BannerShapes.solve(image, colors, cloths, dyes, masks, allowed))
                .orElseGet(() -> BannerArt.solve(target, colors, cloths, dyes, masks, allowed));
        return result(design, BannerArt.preview(target, design.pixels()), (picture.isPresent()
                ? ". Matched by the shapes in the picture, compare both sides of the preview"
                : ". Average colour difference from the drawing: " + Math.round(design.difference()) + "%")
                + (without.isEmpty() ? "" : ". Left out, the pattern item is not owned: " + without));
    }

    public static Result compose(AiPlayer player, String base, List<String> patterns) throws IOException {
        int most = player.gameMode.isCreative() ? MAX_LAYERS : LOOM_LAYERS;
        if (patterns.size() > most) {
            throw new IllegalArgumentException("At most " + most + " patterns");
        }
        List<BannerArt.Mask> masks = new ArrayList<>();
        List<String> needed = new ArrayList<>();
        for (Holder.Reference<BannerPattern> pattern : patterns(player)) {
            masks.add(new BannerArt.Mask(pattern.key().identifier().toString(), alpha(pattern.value().assetId())));
        }
        BannerArt.Design design = BannerArt.composed(base, patterns, colors(), masks);
        design.layers().forEach(layer -> patterns(player).stream()
                .filter(pattern -> pattern.key().identifier().toString().equals(layer.pattern()))
                .findFirst().flatMap(Decorating::patternItem).ifPresent(item -> needed.add(Items.id(item))));
        return result(design, BannerArt.preview(design.pixels(), design.pixels()),
                needed.isEmpty() || player.gameMode.isCreative() ? "" : ". Survival needs " + needed);
    }

    private static List<Holder.Reference<BannerPattern>> patterns(AiPlayer player) {
        return player.level().registryAccess().lookupOrThrow(Registries.BANNER_PATTERN).listElements()
                .filter(pattern -> !pattern.key().identifier().getPath().equals("base")).toList();
    }

    private static Result result(BannerArt.Design design, String preview, String remark) {
        String state = "minecraft:" + design.base() + "_banner[rotation=0]";
        Schematic schematic = new Schematic("TestMCP agent", 1, 1, 1, List.of(new Schematic.Voxel(0, 0, 0, state,
                new Decoration(Decoration.Side.BLANK, Decoration.Side.BLANK, false, design.layers()))));
        String report = design.base() + " banner, layers in order: " + (design.layers().isEmpty() ? "none"
                : design.layers().stream().map(layer -> layer.color() + " " + layer.pattern()
                .substring(layer.pattern().indexOf(':') + 1)).collect(Collectors.joining(", ")))
                + remark;
        return new Result(schematic, report, preview);
    }

    private static float[] alpha(Identifier asset) throws IOException {
        Identifier texture = asset.withPath(path -> "textures/entity/banner/" + path + ".png");
        try (InputStream input = Minecraft.getInstance().getResourceManager().open(texture)) {
            BufferedImage image = ImageIO.read(input);
            int scale = Math.max(1, image.getWidth() / 64);
            float[] alpha = new float[BannerArt.WIDTH * BannerArt.HEIGHT];
            for (int y = 0; y < BannerArt.HEIGHT; y++) {
                for (int x = 0; x < BannerArt.WIDTH; x++) {
                    alpha[y * BannerArt.WIDTH + x] = (image.getRGB((x + 1) * scale, (y + 1) * scale) >>> 24) / 255F;
                }
            }
            return alpha;
        }
    }
}
