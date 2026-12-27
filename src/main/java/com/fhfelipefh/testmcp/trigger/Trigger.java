package com.fhfelipefh.testmcp.trigger;

import java.util.List;

public record Trigger(String name, Condition when, List<Step> actions, int priority, int cooldownSeconds) {

    public record Condition(String type, String target, int radius, int value, String around, List<String> phrases) {

        public Condition {
            phrases = phrases == null ? List.of() : List.copyOf(phrases);
        }

        public Condition(String type, String target, int radius, int value, String around) {
            this(type, target, radius, value, around, List.of());
        }
    }

    public record Step(String action, String item, int count, int x, int y, int z, String message, boolean deliver,
                       String place, Condition only, Condition loop, String data) {

        public Step {
            place = place == null ? "" : place;
            data = data == null ? "" : data;
        }

        public Step(String action, String item, int count, int x, int y, int z, String message, boolean deliver) {
            this(action, item, count, x, y, z, message, deliver, "", null, null, "");
        }
    }

    public boolean command() {
        return when.type().equals(TriggerParser.COMMAND);
    }
}
