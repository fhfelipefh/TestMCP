package com.fhfelipefh.testmcp.security;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public record AccessToken(String value) {

    private static final int BYTES = 32;

    public static AccessToken generate() {
        byte[] random = new byte[BYTES];
        new SecureRandom().nextBytes(random);
        return new AccessToken(Base64.getUrlEncoder().withoutPadding().encodeToString(random));
    }

    public static AccessToken loadOrCreate(Path file) {
        try {
            if (Files.exists(file)) {
                String stored = Files.readString(file).trim();
                if (stored.length() >= BYTES) {
                    return new AccessToken(stored);
                }
            }
            AccessToken token = generate();
            Files.createDirectories(file.getParent());
            Files.writeString(file, token.value());
            return token;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public boolean matches(String header) {
        if (header == null || !header.startsWith("Bearer ")) {
            return false;
        }
        return MessageDigest.isEqual(value.getBytes(StandardCharsets.UTF_8),
                header.substring("Bearer ".length()).trim().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public String toString() {
        return "AccessToken[hidden]";
    }
}
