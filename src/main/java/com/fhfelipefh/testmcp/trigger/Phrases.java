package com.fhfelipefh.testmcp.trigger;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Phrases {

    public static final String NUMBER = "{n}";
    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");
    private static final Pattern NOISE = Pattern.compile("[^a-z0-9{} ]+");
    private static final Pattern SPACES = Pattern.compile(" +");

    private Phrases() {
    }

    public static String normalize(String text) {
        String plain = ACCENTS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("");
        String words = NOISE.matcher(plain.toLowerCase(Locale.ROOT)).replaceAll(" ");
        return SPACES.matcher(words).replaceAll(" ").strip();
    }

    public static OptionalInt match(List<String> phrases, String said) {
        String text = normalize(said);
        for (String phrase : phrases) {
            String[] parts = normalize(phrase).split(Pattern.quote(NUMBER), -1);
            StringBuilder expression = new StringBuilder(Pattern.quote(parts[0]));
            for (int index = 1; index < parts.length; index++) {
                expression.append("([0-9]{1,4})").append(Pattern.quote(parts[index]));
            }
            Matcher matcher = Pattern.compile(expression.toString()).matcher(text);
            if (matcher.matches()) {
                return OptionalInt.of(matcher.groupCount() > 0 ? Integer.parseInt(matcher.group(1)) : 0);
            }
        }
        return OptionalInt.empty();
    }
}
