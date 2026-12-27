package com.fhfelipefh.testmcp.trigger;

import java.util.stream.Collectors;
import java.util.Optional;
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
    public static final String ITEM = "{item}";
    public static final String PLACE = "{place}";
    private static final Pattern SLOT = Pattern.compile("\\{(n|item|place)\\}");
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
            Set.of("ligue", "liga", "acione", "aciona"),
            Set.of("quebre", "quebra", "break", "rompe"),
            Set.of("madeira", "tronco", "lenha", "wood", "log", "madera"));

    private Phrases() {
    }

    public static String normalize(String text) {
        String plain = ACCENTS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("");
        String words = NOISE.matcher(plain.toLowerCase(Locale.ROOT)).replaceAll(" ");
        return SPACES.matcher(words).replaceAll(" ").strip();
    }

    public record Slots(int number, String item, String place) {

        public static final Slots NONE = new Slots(0, "", "");
    }

    public static Optional<Slots> match(List<String> phrases, String said) {
        String text = normalize(said);
        return exact(phrases, text).or(() -> loose(phrases, text));
    }

    private static Optional<Slots> exact(List<String> phrases, String text) {
        for (String phrase : phrases) {
            String template = normalize(phrase);
            Matcher slots = SLOT.matcher(template);
            StringBuilder expression = new StringBuilder();
            int end = 0;
            while (slots.find()) {
                expression.append(Pattern.quote(template.substring(end, slots.start())));
                expression.append(slots.group(1).equals("n") ? "(?<n>[0-9]{1,4})" : "(?<" + slots.group(1) + ">.+?)");
                end = slots.end();
            }
            expression.append(Pattern.quote(template.substring(end)));
            Matcher matcher = Pattern.compile(expression.toString()).matcher(text);
            if (matcher.matches()) {
                return Optional.of(slots(template, matcher));
            }
        }
        return Optional.empty();
    }

    private static Optional<Slots> loose(List<String> phrases, String text) {
        String fillers = "(?:(?:" + String.join("|", FILLERS) + ") )*";
        for (String phrase : phrases) {
            String template = normalize(phrase);
            if (!open(template)) {
                continue;
            }
            StringBuilder expression = new StringBuilder(fillers);
            int literals = 0;
            for (String word : template.split(" ")) {
                Matcher slot = SLOT.matcher(word);
                if (slot.matches()) {
                    String value = slot.group(1).equals("n") ? "(?<n>[0-9]{1,4})" : "(?<" + slot.group(1) + ">.+?)";
                    expression.append(value).append(' ').append(fillers);
                } else if (!FILLERS.contains(word)) {
                    expression.append(variants(word)).append(' ').append(fillers);
                    literals++;
                }
            }
            Matcher matcher = Pattern.compile(expression.toString()).matcher(text + " ");
            if (literals > 0 && matcher.matches()) {
                return Optional.of(slots(template, matcher));
            }
        }
        return Optional.empty();
    }

    private static String variants(String word) {
        String singular = singular(word);
        Set<String> group = SYNONYMS.stream().filter(words -> words.contains(singular)).findFirst()
                .orElse(Set.of(singular));
        return group.stream().sorted().map(Pattern::quote).collect(Collectors.joining("|", "(?:", ")s?"));
    }

    private static String singular(String word) {
        return word.length() > 3 && word.endsWith("s") ? word.substring(0, word.length() - 1) : word;
    }

    private static Slots slots(String template, Matcher matcher) {
        return new Slots(template.contains(NUMBER) ? Integer.parseInt(matcher.group("n")) : 0,
                template.contains(ITEM) ? matcher.group("item") : "",
                template.contains(PLACE) ? matcher.group("place") : "");
    }

    public static boolean open(String phrase) {
        return phrase.contains(ITEM) || phrase.contains(PLACE);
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
            String singular = singular(word);
            words.add(SYNONYMS.stream().filter(group -> group.contains(singular)).findFirst()
                    .map(group -> group.stream().sorted().findFirst().orElse(singular)).orElse(singular));
        }
        return words;
    }
}
