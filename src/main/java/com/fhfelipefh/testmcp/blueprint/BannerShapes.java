package com.fhfelipefh.testmcp.blueprint;

import java.util.Arrays;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BannerShapes {

    private static final int SIDE = 160;
    private static final int GRID = 32;
    private static final double SMALLEST_SHARE = 0.02;
    private static final double LIGHTNESS = 0.5;
    private static final double PLACE = 0.6;
    private static final double SIZE = 0.2;
    private static final double EXTRA_LAYER = 0.07;
    private static final double TRIMMING = 0.15;
    private static final double WORST = 0.15;
    private static final double DOMINANCE = 0.3;
    private static final double COLOURFUL = 0.05;
    private static final double BORDER_SHARE = 0.1;
    private static final float SOLID = 0.5F;
    private static final float FAINT = 0.1F;
    private static final double MOSTLY_FADED = 0.5;
    private static final List<List<String>> TRIMS = List.of(List.of("stripe_top", "stripe_bottom"),
            List.of("stripe_left", "stripe_right"), List.of("border"), List.of("curly_border"),
            List.of("stripe_top", "stripe_bottom", "border"));

    private record Box(double left, double top, double width, double height) {
    }

    private record Shape(List<String> patterns, List<String> trims, Box box, boolean[] grid) {
    }

    private record Region(String color, boolean[] mask, int area) {
    }

    private BannerShapes() {
    }

    private record Plan(String base, List<String> layers, double quality) {
    }

    public static BannerArt.Design solve(BufferedImage image, Map<String, Integer> colors, Set<String> bases,
                                         Map<String, Integer> dyes, List<BannerArt.Mask> masks, int maxLayers) {
        double scale = Math.min(1.0, (double) SIDE / Math.max(image.getWidth(), image.getHeight()));
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        List<String> names = colors.keySet().stream()
                .filter(name -> bases.contains(name) || dyes.getOrDefault(name, 0) > 0).toList();
        if (names.isEmpty()) {
            throw new IllegalArgumentException("No dye available");
        }
        String[] pixels = quantized(image, width, height, names, colors);
        List<Shape> shapes = shapes(masks.stream().filter(BannerShapes::crisp).toList());
        Plan best = null;
        for (String base : candidates(pixels, width, height, names, bases)) {
            Plan plan = plan(pixels, width, height, base, names, dyes, shapes, maxLayers);
            if (best == null || plan.quality() > best.quality()) {
                best = plan;
            }
        }
        return BannerArt.composed(best.base(), best.layers(), colors, masks);
    }

    private static List<String> candidates(String[] pixels, int width, int height, List<String> names,
                                           Set<String> bases) {
        Map<String, Integer> edge = new HashMap<>();
        int total = 0;
        for (int pixel = 0; pixel < pixels.length; pixel++) {
            if (bordering(pixel, width, height)) {
                edge.merge(pixels[pixel], 1, Integer::sum);
                total++;
            }
        }
        double least = total * BORDER_SHARE;
        List<String> found = names.stream().filter(bases::contains)
                .filter(name -> edge.getOrDefault(name, 0) >= least).toList();
        if (!found.isEmpty()) {
            return found;
        }
        return List.of(names.stream().filter(bases::contains)
                .max(Comparator.comparingInt((String name) -> edge.getOrDefault(name, 0)))
                .orElse(bases.iterator().next()));
    }

    private static Plan plan(String[] pixels, int width, int height, String base, List<String> names,
                             Map<String, Integer> dyes, List<Shape> shapes, int maxLayers) {
        List<Region> regions = new ArrayList<>();
        for (String name : names) {
            boolean[] mask = name.equals(base) ? islands(pixels, name, width, height)
                    : filled(pixels, name, width, height);
            int area = count(mask);
            if (area >= SMALLEST_SHARE * pixels.length) {
                regions.add(new Region(name, mask, area));
            }
        }
        regions.sort(Comparator.comparingInt(Region::area).reversed());
        List<String> layers = new ArrayList<>();
        Map<String, Integer> used = new HashMap<>();
        double matched = 0;
        double total = 0;
        for (Region region : regions) {
            Box box = box(region.mask(), width, height);
            boolean[] grid = sampled(region.mask(), width, height, box);
            Shape chosen = null;
            double score = WORST;
            for (Shape shape : shapes) {
                boolean affordable = layers.size() + shape.patterns().size() + shape.trims().size() <= maxLayers
                        && used.getOrDefault(region.color(), 0) + shape.patterns().size()
                        <= dyes.getOrDefault(region.color(), 0)
                        && (shape.trims().isEmpty() || layers.isEmpty()
                        && shape.trims().size() <= dyes.getOrDefault(base, 0));
                if (affordable) {
                    double found = score(box, grid, shape);
                    if (found > score) {
                        score = found;
                        chosen = shape;
                    }
                }
            }
            total += region.area();
            if (chosen != null) {
                matched += score * region.area();
                for (String pattern : chosen.patterns()) {
                    layers.add(region.color() + " " + pattern);
                    used.merge(region.color(), 1, Integer::sum);
                }
                for (String trim : chosen.trims()) {
                    layers.add(base + " " + trim);
                    used.merge(base, 1, Integer::sum);
                }
            }
        }
        long dominant = Arrays.stream(pixels).filter(base::equals).count();
        return new Plan(base, layers, (total == 0 ? 1 : matched / total) + DOMINANCE * dominant / pixels.length);
    }

    private static List<Shape> shapes(List<BannerArt.Mask> masks) {
        List<Shape> shapes = new ArrayList<>();
        for (int first = 0; first < masks.size(); first++) {
            boolean[] single = solid(masks.get(first));
            add(shapes, List.of(masks.get(first).pattern()), List.of(), single);
            for (int second = first + 1; second < masks.size(); second++) {
                boolean[] other = solid(masks.get(second));
                boolean[] union = new boolean[single.length];
                for (int pixel = 0; pixel < union.length; pixel++) {
                    union[pixel] = single[pixel] || other[pixel];
                }
                add(shapes, List.of(masks.get(first).pattern(), masks.get(second).pattern()), List.of(), union);
            }
            for (List<String> trim : TRIMS) {
                List<BannerArt.Mask> cutting = masks.stream()
                        .filter(mask -> trim.contains(mask.pattern().substring(mask.pattern().indexOf(':') + 1)))
                        .toList();
                if (cutting.size() != trim.size()) {
                    continue;
                }
                boolean[] left = single.clone();
                for (BannerArt.Mask mask : cutting) {
                    boolean[] cut = solid(mask);
                    for (int pixel = 0; pixel < left.length; pixel++) {
                        left[pixel] &= !cut[pixel];
                    }
                }
                add(shapes, List.of(masks.get(first).pattern()), cutting.stream().map(BannerArt.Mask::pattern)
                        .toList(), left);
            }
        }
        return shapes;
    }

    private static boolean crisp(BannerArt.Mask mask) {
        int painted = 0;
        int faded = 0;
        for (float alpha : mask.alpha()) {
            painted += alpha > FAINT ? 1 : 0;
            faded += alpha > FAINT && alpha < 1 - FAINT ? 1 : 0;
        }
        return faded < painted * MOSTLY_FADED;
    }

    private static boolean[] solid(BannerArt.Mask mask) {
        boolean[] solid = new boolean[BannerArt.WIDTH * BannerArt.HEIGHT];
        for (int pixel = 0; pixel < solid.length; pixel++) {
            solid[pixel] = mask.alpha()[pixel] >= SOLID;
        }
        return solid;
    }

    private static void add(List<Shape> shapes, List<String> patterns, List<String> trims, boolean[] mask) {
        if (count(mask) > 0) {
            Box box = box(mask, BannerArt.WIDTH, BannerArt.HEIGHT);
            shapes.add(new Shape(patterns, trims, box, sampled(mask, BannerArt.WIDTH, BannerArt.HEIGHT, box)));
        }
    }

    private static double score(Box box, boolean[] grid, Shape shape) {
        int both = 0;
        int either = 0;
        for (int cell = 0; cell < grid.length; cell++) {
            both += grid[cell] && shape.grid()[cell] ? 1 : 0;
            either += grid[cell] || shape.grid()[cell] ? 1 : 0;
        }
        Box other = shape.box();
        double place = Math.abs(box.left() + box.width() / 2 - other.left() - other.width() / 2)
                + Math.abs(box.top() + box.height() / 2 - other.top() - other.height() / 2);
        double size = Math.abs(box.width() - other.width()) + Math.abs(box.height() - other.height());
        return (double) both / either - PLACE * place - SIZE * size
                - (shape.patterns().size() - 1) * EXTRA_LAYER - (shape.trims().isEmpty() ? 0 : TRIMMING);
    }

    private static String[] quantized(BufferedImage image, int width, int height, List<String> names,
                                      Map<String, Integer> colors) {
        String[] pixels = new String[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = image.getRGB(x * image.getWidth() / width, y * image.getHeight() / height);
                pixels[y * width + x] = argb >>> 24 < 128 ? null : nearest(argb, names, colors);
            }
        }
        List<String> common = names.stream().filter(name -> {
            long found = 0;
            for (String pixel : pixels) {
                found += name.equals(pixel) ? 1 : 0;
            }
            return found >= SMALLEST_SHARE * pixels.length;
        }).toList();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                String pixel = pixels[y * width + x];
                if (pixel == null || !common.contains(pixel)) {
                    int argb = image.getRGB(x * image.getWidth() / width, y * image.getHeight() / height);
                    pixels[y * width + x] = nearest(argb >>> 24 < 128 ? 0xffffff : argb,
                            common.isEmpty() ? names : common, colors);
                }
            }
        }
        return pixels;
    }

    private static String nearest(int color, List<String> names, Map<String, Integer> colors) {
        double[] wanted = oklab(color);
        List<String> hued = names.stream().filter(name -> colourful(oklab(colors.get(name)))).toList();
        return (colourful(wanted) && !hued.isEmpty() ? hued : names).stream().min(Comparator.comparingDouble(name -> {
            double[] found = oklab(colors.get(name));
            double light = wanted[0] - found[0];
            double green = wanted[1] - found[1];
            double blue = wanted[2] - found[2];
            return LIGHTNESS * light * light + green * green + blue * blue;
        })).orElseThrow();
    }

    private static boolean colourful(double[] lab) {
        return Math.hypot(lab[1], lab[2]) > COLOURFUL;
    }

    private static double[] oklab(int color) {
        double red = linear(color >> 16 & 0xff);
        double green = linear(color >> 8 & 0xff);
        double blue = linear(color & 0xff);
        double l = Math.cbrt(0.4122214708 * red + 0.5363325363 * green + 0.0514459929 * blue);
        double m = Math.cbrt(0.2119034982 * red + 0.6806995451 * green + 0.1073969566 * blue);
        double s = Math.cbrt(0.0883024619 * red + 0.2817188376 * green + 0.6299787005 * blue);
        return new double[]{0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
                1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
                0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s};
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    private static boolean bordering(int pixel, int width, int height) {
        int x = pixel % width;
        int y = pixel / width;
        return x == 0 || y == 0 || x == width - 1 || y == height - 1;
    }

    private static boolean[] filled(String[] pixels, String name, int width, int height) {
        boolean[] outside = new boolean[pixels.length];
        Deque<Integer> open = new ArrayDeque<>();
        boolean any = false;
        for (int pixel = 0; pixel < pixels.length; pixel++) {
            any |= name.equals(pixels[pixel]);
            if (bordering(pixel, width, height) && !name.equals(pixels[pixel])) {
                outside[pixel] = true;
                open.add(pixel);
            }
        }
        while (!open.isEmpty()) {
            int pixel = open.poll();
            int x = pixel % width;
            int[] around = {x > 0 ? pixel - 1 : -1, x < width - 1 ? pixel + 1 : -1, pixel - width, pixel + width};
            for (int next : around) {
                if (next >= 0 && next < pixels.length && !outside[next] && !name.equals(pixels[next])) {
                    outside[next] = true;
                    open.add(next);
                }
            }
        }
        boolean[] mask = new boolean[pixels.length];
        for (int pixel = 0; any && pixel < pixels.length; pixel++) {
            mask[pixel] = !outside[pixel];
        }
        return mask;
    }

    private static boolean[] islands(String[] pixels, String name, int width, int height) {
        boolean[] mask = new boolean[pixels.length];
        Deque<Integer> open = new ArrayDeque<>();
        for (int pixel = 0; pixel < pixels.length; pixel++) {
            mask[pixel] = name.equals(pixels[pixel]);
            if (mask[pixel] && bordering(pixel, width, height)) {
                mask[pixel] = false;
                open.add(pixel);
            }
        }
        while (!open.isEmpty()) {
            int pixel = open.poll();
            int x = pixel % width;
            int[] around = {x > 0 ? pixel - 1 : -1, x < width - 1 ? pixel + 1 : -1, pixel - width, pixel + width};
            for (int next : around) {
                if (next >= 0 && next < pixels.length && mask[next]) {
                    mask[next] = false;
                    open.add(next);
                }
            }
        }
        return mask;
    }

    private static int count(boolean[] mask) {
        int count = 0;
        for (boolean set : mask) {
            count += set ? 1 : 0;
        }
        return count;
    }

    private static Box box(boolean[] mask, int width, int height) {
        int left = width;
        int top = height;
        int right = 0;
        int bottom = 0;
        for (int pixel = 0; pixel < mask.length; pixel++) {
            if (mask[pixel]) {
                left = Math.min(left, pixel % width);
                right = Math.max(right, pixel % width + 1);
                top = Math.min(top, pixel / width);
                bottom = Math.max(bottom, pixel / width + 1);
            }
        }
        return new Box((double) left / width, (double) top / height, (double) (right - left) / width,
                (double) (bottom - top) / height);
    }

    private static boolean[] sampled(boolean[] mask, int width, int height, Box box) {
        boolean[] grid = new boolean[GRID * GRID];
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                int fromX = (int) ((box.left() + box.width() * (x + 0.5) / GRID) * width);
                int fromY = (int) ((box.top() + box.height() * (y + 0.5) / GRID) * height);
                grid[y * GRID + x] = mask[Math.min(height - 1, fromY) * width + Math.min(width - 1, fromX)];
            }
        }
        return grid;
    }
}
