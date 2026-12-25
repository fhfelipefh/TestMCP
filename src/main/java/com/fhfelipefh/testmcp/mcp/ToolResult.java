package com.fhfelipefh.testmcp.mcp;

import com.google.gson.JsonElement;

public record ToolResult(boolean error, String text, String imageBase64) {

    public static ToolResult ok(String text) {
        return new ToolResult(false, text, null);
    }

    public static ToolResult json(JsonElement element) {
        return new ToolResult(false, element.toString(), null);
    }

    public static ToolResult image(String text, String base64Png) {
        return new ToolResult(false, text, base64Png);
    }

    public static ToolResult fail(String text) {
        return new ToolResult(true, text, null);
    }
}
