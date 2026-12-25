package com.fhfelipefh.testmcp.security;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public record TestMcpSettings(int port, boolean readOnly, List<Consent> consents) {

    public static final int DEFAULT_PORT = 25599;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static TestMcpSettings defaults() {
        return new TestMcpSettings(DEFAULT_PORT, false, List.of());
    }

    public static TestMcpSettings load(Path file) {
        if (!Files.exists(file)) {
            return defaults();
        }
        try {
            TestMcpSettings stored = GSON.fromJson(Files.readString(file), TestMcpSettings.class);
            if (stored == null) {
                return defaults();
            }
            int port = stored.port > 0 && stored.port < 65536 ? stored.port : DEFAULT_PORT;
            List<Consent> consents = stored.consents == null ? List.of() : stored.consents;
            return new TestMcpSettings(port, stored.readOnly, consents);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } catch (JsonParseException exception) {
            return defaults();
        }
    }

    public void save(Path file) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(this));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public void apply(ControlState control) {
        control.setReadOnly(readOnly);
        consents.stream().filter(consent -> consent != null).forEach(consent -> control.setConsent(consent, true));
    }

    public static TestMcpSettings capture(int port, ControlState control) {
        List<Consent> granted = new ArrayList<>();
        for (Consent consent : Consent.values()) {
            if (consent != Consent.NONE && control.granted(consent)) {
                granted.add(consent);
            }
        }
        return new TestMcpSettings(port, control.readOnly(), granted);
    }
}
