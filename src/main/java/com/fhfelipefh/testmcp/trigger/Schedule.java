package com.fhfelipefh.testmcp.trigger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Schedule {

    public static final String AT_TIME = "at_time";
    public static final String EVERY = "every_minutes";

    private static final long TICKS_PER_DAY = 24000;
    private static final long TICKS_PER_HOUR = 1000;
    private static final int FIRST_HOUR = 6;
    private static final long TICKS_PER_MINUTE = 1200;

    private static final Pattern INTERVAL = Pattern.compile(
            "(?:a cada|every|cada) (\\d{1,3}) (?:minutos?|minutes?) (.+)");
    private static final Map<String, Integer> MOMENTS = Map.of(
            "todo amanhecer|ao amanhecer|toda manha|every dawn|every morning|cada amanecer", 6,
            "todo meio dia|ao meio dia|every noon|cada mediodia", 12,
            "todo anoitecer|ao anoitecer|toda noite|every dusk|every night|cada noche", 19);

    public record Request(String type, int value, String task) {
    }

    private final Map<String, Long> fired = new HashMap<>();

    public static Optional<Request> parse(String words) {
        Matcher interval = INTERVAL.matcher(words);
        if (interval.matches()) {
            return Optional.of(new Request(EVERY, Math.max(1, Integer.parseInt(interval.group(1))), interval.group(2)));
        }
        for (Map.Entry<String, Integer> moment : MOMENTS.entrySet()) {
            for (String start : moment.getKey().split("\\|")) {
                if (words.startsWith(start + " ")) {
                    return Optional.of(new Request(AT_TIME, moment.getValue(), words.substring(start.length() + 1)));
                }
            }
        }
        return Optional.empty();
    }

    public static boolean timed(Trigger.Condition condition) {
        return List.of(AT_TIME, EVERY).contains(condition.type());
    }

    public boolean due(String name, Trigger.Condition condition, long clock, long ticks) {
        if (condition.type().equals(EVERY)) {
            long last = fired.computeIfAbsent(name, ignored -> ticks);
            if (ticks - last < condition.value() * TICKS_PER_MINUTE) {
                return false;
            }
            fired.put(name, ticks);
            return true;
        }
        long day = (clock + FIRST_HOUR * TICKS_PER_HOUR) / TICKS_PER_DAY;
        long hour = (clock / TICKS_PER_HOUR + FIRST_HOUR) % 24;
        if (hour != condition.value() || Long.valueOf(day).equals(fired.get(name))) {
            return false;
        }
        fired.put(name, day);
        return true;
    }

    public void forget(String name) {
        fired.remove(name);
    }
}
