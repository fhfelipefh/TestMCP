package com.fhfelipefh.testmcp.blueprint;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record Anchor(Kind kind, int x, int y, int z, String text) {

    public enum Kind {
        OWNER, COORDINATES, PORTAL, PLACE, FRONT, BACK, RIGHT, LEFT, NORTH, SOUTH, EAST, WEST
    }

    public static final Anchor HERE = new Anchor(Kind.OWNER, 0, 0, 0, "");

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern COORDINATES = Pattern.compile("(-?\\d{1,8})[ ,]+(-?\\d{1,4})[ ,]+(-?\\d{1,8})");
    private static final Pattern OFFSET = Pattern.compile("(\\d{1,3}) (?:blocos?|blocks?|bloques?)(.*)");
    private static final Pattern ME = Pattern.compile("(?:.*\\b(?:aqui|here|onde (?:eu )?estou|where i am|"
            + "where i'm standing|donde estoy)\\b.*|)");
    private static final Pattern FILLER = Pattern.compile(
            "^(?:com o centro |with the center |con el centro )?(?:(?:no|na|em|in|at|en|on) )?(?:(?:o|a|the|el|la) )?");

    private static final List<Direction> DIRECTIONS = List.of(
            new Direction(Kind.FRONT, "frente|front|delante|adiante|ahead"),
            new Direction(Kind.BACK, "atras|behind|tras"),
            new Direction(Kind.RIGHT, "direita|right|derecha"),
            new Direction(Kind.LEFT, "esquerda|left|izquierda"),
            new Direction(Kind.NORTH, "norte|north"),
            new Direction(Kind.SOUTH, "sul|south|sur"),
            new Direction(Kind.EAST, "leste|east|este"),
            new Direction(Kind.WEST, "oeste|west"));

    private record Direction(Kind kind, String words) {
    }

    public static String plain(String text) {
        return MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("")
                .toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").replaceAll("[.!?]+$", "").strip();
    }

    public static Anchor parse(String said) {
        String text = plain(said);
        Matcher coordinates = COORDINATES.matcher(text);
        if (coordinates.find()) {
            return new Anchor(Kind.COORDINATES, Integer.parseInt(coordinates.group(1)),
                    Integer.parseInt(coordinates.group(2)), Integer.parseInt(coordinates.group(3)), "");
        }
        Matcher offset = OFFSET.matcher(text);
        if (offset.find()) {
            for (Direction direction : DIRECTIONS) {
                if (offset.group(2).matches(".*\\b(?:" + direction.words() + ")\\b.*")) {
                    return new Anchor(direction.kind(), Integer.parseInt(offset.group(1)), 0, 0, "");
                }
            }
        }
        if (text.contains("portal")) {
            return new Anchor(Kind.PORTAL, 0, 0, 0, "");
        }
        if (ME.matcher(text).matches()) {
            return HERE;
        }
        return new Anchor(Kind.PLACE, 0, 0, 0, FILLER.matcher(text).replaceFirst("").strip());
    }
}
