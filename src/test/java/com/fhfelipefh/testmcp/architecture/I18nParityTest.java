package com.fhfelipefh.testmcp.architecture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class I18nParityTest {

    private static final Path LANGUAGES = Path.of("src", "main", "resources", "assets", "testmcp", "lang");
    private static final Set<String> REQUIRED = Set.of("en_us", "pt_br", "es_es");
    private static final Pattern LOCALE = Pattern.compile("[a-z]{2,3}_[a-z]{2,4}");
    private static final Pattern KEY = Pattern.compile("\"(testmcp\\.(client|companion|consent|control|note|scenario|setup|state)\\.[a-z_]+)\"");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(\\d+\\$)?[sd]");
    private static final Pattern HARDCODED = Pattern.compile("Component\\.literal\\(\\s*\"(?!\\[TestMCP] \")");

    @Test
    void atLeastTheRequiredLanguagesMustExist() throws IOException {
        assertTrue(codes().containsAll(REQUIRED), "missing languages: " + codes());
    }

    @Test
    void languageFilesMustUseMinecraftLocaleCodes() throws IOException {
        for (String code : codes()) {
            assertTrue(LOCALE.matcher(code).matches(), code);
        }
    }

    @Test
    void everyLanguageMustHaveTheSameKeysAndPlaceholders() throws IOException {
        JsonObject english = language("en_us");
        for (String code : codes()) {
            JsonObject other = language(code);
            assertEquals(english.keySet(), other.keySet(), code);
            for (String key : english.keySet()) {
                String text = other.get(key).getAsString();
                assertFalse(text.isBlank(), code + " " + key);
                assertEquals(placeholders(english.get(key).getAsString()), placeholders(text), code + " " + key);
            }
        }
    }

    @Test
    void everyKeyUsedInCodeMustExist() throws IOException {
        JsonObject english = language("en_us");
        for (Path path : Sources.production()) {
            KEY.matcher(Sources.read(path)).results()
                    .forEach(match -> assertTrue(english.has(match.group(1)), match.group(1)));
        }
    }

    @Test
    void interfaceTextMustFollowTheGameLanguage() {
        for (Path path : Sources.production()) {
            assertFalse(HARDCODED.matcher(Sources.read(path)).find(), "hardcoded text in " + path);
        }
    }

    private static List<String> placeholders(String text) {
        return PLACEHOLDER.matcher(text).results().map(MatchResult::group).sorted().toList();
    }

    private static Set<String> codes() throws IOException {
        try (Stream<Path> files = Files.list(LANGUAGES)) {
            return new TreeSet<>(files.map(file -> file.getFileName().toString().replace(".json", "")).toList());
        }
    }

    private static JsonObject language(String code) throws IOException {
        return JsonParser.parseString(Files.readString(LANGUAGES.resolve(code + ".json"))).getAsJsonObject();
    }
}
