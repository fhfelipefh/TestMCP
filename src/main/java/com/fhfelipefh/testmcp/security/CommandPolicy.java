package com.fhfelipefh.testmcp.security;

import java.util.Locale;
import java.util.Set;

public final class CommandPolicy {

    private static final Set<String> CHAT_COMMANDS = Set.of("say", "me", "msg", "tell", "w", "teammsg", "tm",
            "tellraw", "r", "reply");
    private static final Set<String> ELEVATION_COMMANDS = Set.of("op", "deop", "publish");
    private static final Set<String> OWN_ROOTS = Set.of("testmcp", "ia");

    private CommandPolicy() {
    }

    public static String normalize(String command) {
        String trimmed = command.strip();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1).strip();
        }
        return trimmed;
    }

    public static boolean isForbidden(String command) {
        for (String word : normalize(command).toLowerCase(Locale.ROOT).split("\\s+")) {
            String name = word.startsWith("minecraft:") ? word.substring("minecraft:".length()) : word;
            if (ELEVATION_COMMANDS.contains(name) || OWN_ROOTS.contains(name)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isChat(String command) {
        for (String word : normalize(command).toLowerCase(Locale.ROOT).split("\\s+")) {
            String name = word.startsWith("minecraft:") ? word.substring("minecraft:".length()) : word;
            if (CHAT_COMMANDS.contains(name)) {
                return true;
            }
        }
        return false;
    }
}
