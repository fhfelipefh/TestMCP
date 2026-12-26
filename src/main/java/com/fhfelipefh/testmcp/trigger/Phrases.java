package com.fhfelipefh.testmcp.trigger;

import java.util.HashSet;
import java.util.Set;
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
    private static final Pattern DIGITS = Pattern.compile("[0-9]{1,4}");
    private static final Pattern SPACES = Pattern.compile(" +");

    private static final Set<String> FILLERS = Set.of("me", "um", "uma", "umas", "uns", "o", "a", "os", "as",
            "por", "favor", "please", "pra", "para", "mim", "de", "my", "the", "some", "for", "el", "la", "los");
    private static final List<Set<String>> SYNONYMS = List.of(
            Set.of("pegue", "pega", "traga", "traz", "arruma", "arrume", "consiga", "consegue", "busque", "busca",
                    "get", "bring", "fetch", "trae", "consigue", "coge"),
            Set.of("mate", "mata", "ataque", "ataca", "kill"),
            Set.of("guarde", "guarda", "deposite", "deposita", "store"),
            Set.of("minere", "minera", "mine", "mina"),
            Set.of("faz", "faca", "fabrique", "fabrica", "craft", "make", "haz"),
            Set.of("madeira", "tronco", "lenha", "wood", "log", "madera"));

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

    public static double similarity(String phrase, String said) {
        Set<String> first = meaning(phrase);
        Set<String> second = meaning(said);
        if (first.contains("#") && !second.contains("#")) {
            return 0;
        }
        Set<String> shared = new HashSet<>(first);
        shared.retainAll(second);
        Set<String> all = new HashSet<>(first);
        all.addAll(second);
        return all.isEmpty() ? 0 : (double) shared.size() / all.size();
    }

    public static OptionalInt number(String said) {
        Matcher matcher = DIGITS.matcher(said);
        return matcher.find() ? OptionalInt.of(Integer.parseInt(matcher.group())) : OptionalInt.empty();
    }

    private static Set<String> meaning(String text) {
        Set<String> words = new HashSet<>();
        for (String word : normalize(text).split(" ")) {
            if (word.isEmpty() || FILLERS.contains(word)) {
                continue;
            }
            if (word.equals(NUMBER) || DIGITS.matcher(word).matches()) {
                words.add("#");
                continue;
            }
            String singular = word.length() > 3 && word.endsWith("s") ? word.substring(0, word.length() - 1) : word;
            words.add(SYNONYMS.stream().filter(group -> group.contains(singular)).findFirst()
                    .map(group -> group.stream().sorted().findFirst().orElse(singular)).orElse(singular));
        }
        return words;
    }
}
