package com.fhfelipefh.testmcp.architecture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class I18nParityTest {

    private static final Pattern KEY = Pattern.compile("\"(testmcp\\.(control|scenario|setup|state)\\.[a-z_]+)\"");

    @Test
    void portugueseAndEnglishMustHaveTheSameKeys() throws IOException {
        assertEquals(language("en_us").keySet(), language("pt_br").keySet());
    }

    @Test
    void everyKeyUsedInCodeMustExist() throws IOException {
        JsonObject english = language("en_us");
        for (Path path : Sources.production()) {
            Matcher matcher = KEY.matcher(Sources.read(path));
            while (matcher.find()) {
                assertTrue(english.has(matcher.group(1)), matcher.group(1));
            }
        }
    }

    private static JsonObject language(String code) throws IOException {
        Path file = Path.of("src", "main", "resources", "assets", "testmcp", "lang", code + ".json");
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
}
