package com.fhfelipefh.testmcp.client.tool;

import com.fhfelipefh.testmcp.client.gui.RoutinesScreen;
import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.client.gui.SetupScreen;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.security.Consent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.options.InWorldGameRulesScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class GuiTools {

    private static final Map<String, Integer> KEYS = Map.of("enter", InputConstants.KEY_RETURN,
            "escape", InputConstants.KEY_ESCAPE, "tab", InputConstants.KEY_TAB,
            "backspace", InputConstants.KEY_BACKSPACE);

    private GuiTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        Tools.add(runtime, "get_screen", "Describe the open screen and its widgets (modded screens included)",
                ToolSpec.schema(), false, Consent.NONE, (minecraft, arguments) -> Tools.done(describe(minecraft)));
        Tools.add(runtime, "gui_click",
                "Click the open screen by widget index, by GUI x y, or by x_fraction y_fraction",
                ToolSpec.schema("widget:integer", "x:number", "y:number", "x_fraction:number", "y_fraction:number",
                        "button:integer"), true, Consent.NONE,
                (minecraft, arguments) -> guarded(runtime, minecraft, screen -> click(screen, arguments)));
        Tools.add(runtime, "gui_type", "Type text into the focused field of the open screen, or into widget index",
                ToolSpec.schema("text!:string", "widget:integer"), true, Consent.NONE,
                (minecraft, arguments) -> guarded(runtime, minecraft, screen -> type(screen, arguments)));
        Tools.add(runtime, "gui_key", "Press enter, escape, tab or backspace on the open screen",
                ToolSpec.schema("key!:string"), true, Consent.NONE,
                (minecraft, arguments) -> guarded(runtime, minecraft, screen -> {
                    Integer key = KEYS.get(Tools.text(arguments, "key"));
                    if (key == null) {
                        return Tools.fail("Key must be one of " + KEYS.keySet());
                    }
                    screen.keyPressed(new KeyEvent(key, 0, 0));
                    return Tools.ok("Pressed");
                }));
        Tools.add(runtime, "close_screen", "Close the open screen", ToolSpec.schema(), true, Consent.NONE,
                (minecraft, arguments) -> guarded(runtime, minecraft, screen -> {
                    screen.onClose();
                    return Tools.ok("Closed");
                }));
    }

    @FunctionalInterface
    private interface ScreenAction {
        CompletableFuture<ToolResult> apply(Screen screen);
    }

    private static CompletableFuture<ToolResult> guarded(TestMcpRuntime runtime, Minecraft minecraft,
                                                        ScreenAction action) {
        Screen screen = minecraft.gui.screen();
        if (screen == null) {
            return Tools.fail("No screen is open");
        }
        if (screen instanceof SetupScreen || screen instanceof RoutinesScreen || screen instanceof ChatScreen || screen instanceof ConfirmLinkScreen
                || screen instanceof WorldOptionsScreen || screen instanceof InWorldGameRulesScreen
                || screen instanceof OnlineOptionsScreen) {
            return Tools.fail("Only the player may operate this screen");
        }
        if ((screen instanceof AbstractSignEditScreen || screen instanceof BookEditScreen)
                && !runtime.control().granted(Consent.CHAT)) {
            return Tools.fail("Writing signs or books needs the CHAT consent");
        }
        return action.apply(screen);
    }

    private static ToolResult describe(Minecraft minecraft) {
        Screen screen = minecraft.gui.screen();
        JsonObject json = new JsonObject();
        if (screen == null) {
            json.addProperty("screen", "");
            return ToolResult.json(json);
        }
        json.addProperty("screen", screen.getClass().getSimpleName());
        json.addProperty("title", screen.getTitle().getString());
        json.addProperty("width", screen.width);
        json.addProperty("height", screen.height);
        JsonArray widgets = new JsonArray();
        int index = 0;
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget) {
                JsonObject entry = new JsonObject();
                entry.addProperty("widget", index);
                entry.addProperty("type", widget.getClass().getSimpleName());
                entry.addProperty("label", widget.getMessage().getString());
                if (widget instanceof EditBox box) {
                    entry.addProperty("value", box.getValue());
                }
                entry.addProperty("x", widget.getX());
                entry.addProperty("y", widget.getY());
                entry.addProperty("width", widget.getWidth());
                entry.addProperty("height", widget.getHeight());
                entry.addProperty("active", widget.isActive());
                widgets.add(entry);
            }
            index++;
        }
        json.add("widgets", widgets);
        return ToolResult.json(json);
    }

    private static CompletableFuture<ToolResult> click(Screen screen, JsonObject arguments) {
        double x;
        double y;
        if (arguments.has("widget")) {
            int index = Tools.integer(arguments, "widget", -1);
            if (index < 0 || index >= screen.children().size()
                    || !(screen.children().get(index) instanceof AbstractWidget widget)) {
                return Tools.fail("No widget " + index);
            }
            x = widget.getX() + widget.getWidth() / 2.0;
            y = widget.getY() + widget.getHeight() / 2.0;
        } else if (arguments.has("x_fraction")) {
            x = Tools.number(arguments, "x_fraction", 0) * screen.width;
            y = Tools.number(arguments, "y_fraction", 0) * screen.height;
        } else {
            x = Tools.number(arguments, "x", 0);
            y = Tools.number(arguments, "y", 0);
        }
        MouseButtonEvent event = new MouseButtonEvent(x, y,
                new MouseButtonInfo(button(Tools.integer(arguments, "button", 0)), 0));
        boolean handled = screen.mouseClicked(event, false);
        screen.mouseReleased(event);
        return Tools.ok(handled ? "Clicked" : "Nothing handled the click");
    }

    private static int button(int asked) {
        return switch (asked) {
            case 1 -> InputConstants.MOUSE_BUTTON_RIGHT;
            case 2 -> InputConstants.MOUSE_BUTTON_MIDDLE;
            default -> InputConstants.MOUSE_BUTTON_LEFT;
        };
    }

    private static CompletableFuture<ToolResult> type(Screen screen, JsonObject arguments) {
        if (arguments.has("widget")) {
            int index = Tools.integer(arguments, "widget", -1);
            if (index < 0 || index >= screen.children().size()) {
                return Tools.fail("No widget " + index);
            }
            screen.setFocused(screen.children().get(index));
        }
        Tools.text(arguments, "text").codePoints()
                .forEach(point -> screen.charTyped(new CharacterEvent(point)));
        return Tools.ok("Typed");
    }
}
