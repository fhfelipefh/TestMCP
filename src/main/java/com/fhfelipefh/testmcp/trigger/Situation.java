package com.fhfelipefh.testmcp.trigger;

import java.util.Map;

public record Situation(float health, int food, Map<String, Integer> items, boolean inventoryFull, boolean night,
                        double ownerDistance, float ownerHealth, boolean ownerHurt) {

    public boolean matches(Trigger.Condition condition) {
        return switch (condition.type()) {
            case "health_below" -> health < condition.value();
            case "food_below" -> food < condition.value();
            case "item_below" -> items.getOrDefault(condition.target(), 0) < condition.value();
            case "inventory_full" -> inventoryFull;
            case "night" -> night;
            case "owner_far" -> ownerDistance > condition.radius();
            case "owner_health_below" -> ownerHealth >= 0 && ownerHealth < condition.value();
            case "owner_hurt" -> ownerHurt;
            case "instinct" -> true;
            default -> false;
        };
    }
}
