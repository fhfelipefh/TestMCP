package com.fhfelipefh.testmcp.blueprint;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public final class BannerArt {

    public static final int WIDTH = 20;
    public static final int HEIGHT = 40;

    private static final int PIXELS = WIDTH * HEIGHT;
    private static final int CHANNELS = 3;
    private static final float SHADE = 242F / 255F;
    private static final int BEAM = 48;
    private static final int KEPT = BEAM * 3;
    private static final double WORTH = 0.03;
    private static final double CLOSE_ENOUGH = PIXELS * 9.0;
    private static final float[] WEIGHT = {2, 4, 3};
    private static final int MAX_ROWS = 400;
    private static final int PREVIEW_SCALE = 8;
    private static final int PREVIEW_GAP = 16;

    public record Mask(String pattern, float[] alpha) {
    }

    public record Design(String base, List<Decoration.Layer> layers, double difference, int[] pixels) {
    }

    private record State(String base, List<Decoration.Layer> layers, float[] canvas, double error) {
    }

    private record Step(State from, Mask mask, String color, double error) {
    }

    private BannerArt() {
    }

    public static Design solve(int[] target, Map<String, Integer> colors, Set<String> bases,
                               Map<String, Integer> dyes, List<Mask> masks, int maxLayers) {
        float[] wanted = channels(target);
        List<State> beam = new ArrayList<>();
        for (Map.Entry<String, Integer> color : colors.entrySet()) {
            if (bases.contains(color.getKey())) {
                float[] canvas = new float[PIXELS * CHANNELS];
                for (int index = 0; index < canvas.length; index++) {
                    canvas[index] = channel(color.getValue(), index % CHANNELS) * SHADE;
                }
                beam.add(new State(color.getKey(), List.of(), canvas, error(canvas, wanted)));
            }
        }
        if (beam.isEmpty()) {
            throw new IllegalArgumentException("No base colour available");
        }
        beam.sort(Comparator.comparingDouble(State::error));
        State best = beam.getFirst();
        for (int depth = 0; depth < maxLayers && best.error() > CLOSE_ENOUGH; depth++) {
            beam = grow(beam, wanted, colors, dyes, masks);
            if (beam.isEmpty()) {
                break;
            }
            if (beam.getFirst().error() < best.error() * (1 - WORTH)) {
                best = beam.getFirst();
            }
        }
        double difference = 100 * Math.sqrt(best.error() / (PIXELS * 9.0)) / 255;
        return new Design(best.base(), best.layers(), difference, packed(best.canvas()));
    }

    private static List<State> grow(List<State> beam, float[] wanted, Map<String, Integer> colors,
                                    Map<String, Integer> dyes, List<Mask> masks) {
        PriorityQueue<Step> steps = new PriorityQueue<>(Comparator.comparingDouble(Step::error).reversed());
        for (State state : beam) {
            for (Map.Entry<String, Integer> color : colors.entrySet()) {
                long used = state.layers().stream().filter(layer -> layer.color().equals(color.getKey())).count();
                if (used >= dyes.getOrDefault(color.getKey(), 0)) {
                    continue;
                }
                for (Mask mask : masks) {
                    double error = painted(state, mask, color.getValue(), wanted);
                    if (steps.size() < KEPT || error < steps.peek().error()) {
                        steps.add(new Step(state, mask, color.getKey(), error));
                        if (steps.size() > KEPT) {
                            steps.poll();
                        }
                    }
                }
            }
        }
        List<Step> ordered = new ArrayList<>(steps);
        ordered.sort(Comparator.comparingDouble(Step::error));
        List<State> next = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (Step step : ordered) {
            float[] canvas = paint(step.from().canvas(), step.mask(), colors.get(step.color()));
            if (next.size() < BEAM && seen.add(Arrays.hashCode(packed(canvas)))) {
                List<Decoration.Layer> layers = new ArrayList<>(step.from().layers());
                layers.add(new Decoration.Layer(step.mask().pattern(), step.color()));
                next.add(new State(step.from().base(), List.copyOf(layers), canvas, step.error()));
            }
        }
        return next;
    }

    private static double painted(State state, Mask mask, int color, float[] wanted) {
        double error = state.error();
        float[] canvas = state.canvas();
        for (int pixel = 0; pixel < PIXELS; pixel++) {
            float alpha = mask.alpha()[pixel];
            if (alpha == 0) {
                continue;
            }
            for (int channel = 0; channel < CHANNELS; channel++) {
                int index = pixel * CHANNELS + channel;
                float after = canvas[index] + (channel(color, channel) * SHADE - canvas[index]) * alpha;
                float now = after - wanted[index];
                float before = canvas[index] - wanted[index];
                error += WEIGHT[channel] * (now * now - before * before);
            }
        }
        return error;
    }

    private static float[] paint(float[] canvas, Mask mask, int color) {
        float[] painted = canvas.clone();
        for (int index = 0; index < painted.length; index++) {
            float alpha = mask.alpha()[index / CHANNELS];
            painted[index] += alpha * (channel(color, index % CHANNELS) * SHADE - painted[index]);
        }
        return painted;
    }

    private static double error(float[] canvas, float[] wanted) {
        double error = 0;
        for (int index = 0; index < canvas.length; index++) {
            float off = canvas[index] - wanted[index];
            error += WEIGHT[index % CHANNELS] * off * off;
        }
        return error;
    }

    private static int channel(int color, int channel) {
        return color >> 16 - 8 * channel & 0xff;
    }

    private static float[] channels(int[] pixels) {
        float[] channels = new float[PIXELS * CHANNELS];
        for (int index = 0; index < channels.length; index++) {
            channels[index] = channel(pixels[index / CHANNELS], index % CHANNELS);
        }
        return channels;
    }

    private static int[] packed(float[] canvas) {
        int[] pixels = new int[PIXELS];
        for (int pixel = 0; pixel < PIXELS; pixel++) {
            pixels[pixel] = Math.round(canvas[pixel * CHANNELS]) << 16
                    | Math.round(canvas[pixel * CHANNELS + 1]) << 8 | Math.round(canvas[pixel * CHANNELS + 2]);
        }
        return pixels;
    }

    public static int[] drawing(JsonObject palette, JsonArray rows, Map<String, Integer> colors) {
        if (rows.isEmpty() || rows.size() > MAX_ROWS) {
            throw new IllegalArgumentException("Give between 1 and " + MAX_ROWS + " rows");
        }
        int width = rows.get(0).getAsString().length();
        if (width == 0 || width > MAX_ROWS || rows.asList().stream()
                .anyMatch(row -> row.getAsString().length() != width)) {
            throw new IllegalArgumentException("All rows must have the same length");
        }
        int[] pixels = new int[PIXELS];
        for (int y = 0; y < HEIGHT; y++) {
            String row = rows.get(y * rows.size() / HEIGHT).getAsString();
            for (int x = 0; x < WIDTH; x++) {
                String key = String.valueOf(row.charAt(x * width / WIDTH));
                Integer color = palette.has(key) ? colors.get(palette.get(key).getAsString()) : null;
                if (color == null) {
                    throw new IllegalArgumentException("The palette must map " + key + " to a dye colour: "
                            + String.join(", ", colors.keySet()));
                }
                pixels[y * WIDTH + x] = dyed(color);
            }
        }
        return pixels;
    }

    public static int dyed(int color) {
        return Math.round(channel(color, 0) * SHADE) << 16 | Math.round(channel(color, 1) * SHADE) << 8
                | Math.round(channel(color, 2) * SHADE);
    }

    public static Design composed(String base, List<String> patterns, Map<String, Integer> colors,
                                  List<Mask> masks) {
        float[] canvas = new float[PIXELS * CHANNELS];
        for (int index = 0; index < canvas.length; index++) {
            canvas[index] = channel(known(colors, base), index % CHANNELS) * SHADE;
        }
        List<Decoration.Layer> layers = new ArrayList<>();
        for (String entry : patterns) {
            String[] parts = entry.strip().split(" +");
            if (parts.length != 2) {
                throw new IllegalArgumentException("Write each pattern as colour and name, such as white skull");
            }
            String name = parts[1].contains(":") ? parts[1] : "minecraft:" + parts[1];
            Mask mask = masks.stream().filter(candidate -> candidate.pattern().equals(name)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("No banner pattern " + parts[1] + ". Use one of "
                            + String.join(", ", masks.stream().map(known -> known.pattern()
                            .substring(known.pattern().indexOf(':') + 1)).sorted().toList())));
            canvas = paint(canvas, mask, known(colors, parts[0]));
            layers.add(new Decoration.Layer(name, parts[0]));
        }
        return new Design(base, layers, 0, packed(canvas));
    }

    private static int known(Map<String, Integer> colors, String name) {
        Integer color = colors.get(name);
        if (color == null) {
            throw new IllegalArgumentException("No dye colour " + name + ". Use one of "
                    + String.join(", ", colors.keySet()));
        }
        return color;
    }

    public static int[] picture(BufferedImage image) {
        double scale = Math.min((double) WIDTH / image.getWidth(), (double) HEIGHT / image.getHeight());
        double left = (WIDTH - image.getWidth() * scale) / 2;
        double top = (HEIGHT - image.getHeight() * scale) / 2;
        int background = average(image, 0, 0, 1, 1);
        int[] pixels = new int[PIXELS];
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                double fromX = (x - left) / scale;
                double fromY = (y - top) / scale;
                boolean outside = x + 0.5 < left || x + 0.5 > WIDTH - left || y + 0.5 < top || y + 0.5 > HEIGHT - top;
                pixels[y * WIDTH + x] = outside ? background
                        : average(image, fromX, fromY, fromX + 1 / scale, fromY + 1 / scale);
            }
        }
        return pixels;
    }

    private static int average(BufferedImage image, double fromX, double fromY, double toX, double toY) {
        int startX = Math.clamp((int) fromX, 0, image.getWidth() - 1);
        int startY = Math.clamp((int) fromY, 0, image.getHeight() - 1);
        int endX = Math.clamp((int) Math.ceil(toX), startX + 1, image.getWidth());
        int endY = Math.clamp((int) Math.ceil(toY), startY + 1, image.getHeight());
        long[] sum = new long[CHANNELS];
        for (int y = startY; y < endY; y++) {
            for (int x = startX; x < endX; x++) {
                int argb = image.getRGB(x, y);
                int alpha = argb >>> 24;
                for (int channel = 0; channel < CHANNELS; channel++) {
                    sum[channel] += (channel(argb, channel) * alpha + 255 * (255 - alpha)) / 255;
                }
            }
        }
        long count = (long) (endX - startX) * (endY - startY);
        return (int) (sum[0] / count) << 16 | (int) (sum[1] / count) << 8 | (int) (sum[2] / count);
    }

    public static String preview(int[] wanted, int[] result) throws IOException {
        int side = WIDTH * PREVIEW_SCALE;
        BufferedImage image = new BufferedImage(side * 2 + PREVIEW_GAP, HEIGHT * PREVIEW_SCALE,
                BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < side; x++) {
                int pixel = y / PREVIEW_SCALE * WIDTH + x / PREVIEW_SCALE;
                image.setRGB(x, y, 0xff000000 | wanted[pixel]);
                image.setRGB(x + side + PREVIEW_GAP, y, 0xff000000 | result[pixel]);
            }
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }
}
