package com.fhfelipefh.testmcp.blueprint;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public record ReferenceImages(Path folder) {

    private static final int MAX_SIDE = 1024;
    private static final long MAX_BYTES = 20_000_000;

    public List<String> names() throws IOException {
        Files.createDirectories(folder);
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString())
                    .filter(name -> name.toLowerCase(Locale.ROOT).matches(".+[.](png|jpe?g)")).sorted().toList();
        }
    }

    public BufferedImage image(String name) throws IOException {
        if (!names().contains(name)) {
            throw new IOException("No image " + name + " in " + folder);
        }
        Path file = folder.resolve(name);
        if (Files.size(file) > MAX_BYTES) {
            throw new IOException("Image too large");
        }
        BufferedImage image = ImageIO.read(file.toFile());
        if (image == null) {
            throw new IOException("Not a readable image");
        }
        return image;
    }

    public String png(String name) throws IOException {
        BufferedImage image = image(name);
        double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(image.getWidth(), image.getHeight()));
        BufferedImage resized = new BufferedImage(Math.max(1, (int) (image.getWidth() * scale)),
                Math.max(1, (int) (image.getHeight() * scale)), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = resized.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(image, 0, 0, resized.getWidth(), resized.getHeight(), null);
        graphics.dispose();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(resized, "png", bytes);
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }
}
