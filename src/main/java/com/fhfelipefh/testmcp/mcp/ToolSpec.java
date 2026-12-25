package com.fhfelipefh.testmcp.mcp;

import com.fhfelipefh.testmcp.security.Consent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

public record ToolSpec(String name, String description, JsonObject inputSchema, boolean mutating,
                       Consent consent, ToolHandler handler) {

    public static JsonObject schema(String... fields) {
        JsonObject properties = new JsonObject();
        JsonArray required = new JsonArray();
        for (String field : fields) {
            String[] parts = field.split(":", 2);
            String name = parts[0];
            String type = parts[1];
            if (name.endsWith("!")) {
                name = name.substring(0, name.length() - 1);
                required.add(name);
            }
            JsonObject property = new JsonObject();
            property.addProperty("type", type);
            properties.add(name, property);
        }
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "object");
        schema.add("properties", properties);
        schema.add("required", required);
        return schema;
    }
}
