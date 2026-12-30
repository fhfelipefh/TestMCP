package com.fhfelipefh.testmcp.client.tool;

import java.awt.image.BufferedImage;
import java.util.List;
import com.google.gson.JsonElement;
import com.fhfelipefh.testmcp.client.companion.BannerStudio;
import com.fhfelipefh.testmcp.blueprint.BannerArt;
import com.fhfelipefh.testmcp.client.companion.Construction;
import com.fhfelipefh.testmcp.blueprint.ReferenceImages;
import com.fhfelipefh.testmcp.blueprint.LayeredBlueprint;
import net.minecraft.core.BlockPos;
import java.util.Optional;
import com.fhfelipefh.testmcp.blueprint.Anchor;
import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import com.fhfelipefh.testmcp.client.companion.Supplies;
import com.fhfelipefh.testmcp.mcp.ToolResult;
import com.fhfelipefh.testmcp.mcp.ToolSpec;
import com.fhfelipefh.testmcp.security.Consent;

import java.io.IOException;

public final class BlueprintTools {

    private BlueprintTools() {
    }

    public static void register(TestMcpRuntime runtime) {
        Tools.inWorld(runtime, "ai_blueprint_list", "Blueprint files (.litematic, .schem, .nbt) in "
                + "config/testmcp/blueprints", ToolSpec.schema(), false, Consent.COMPANION,
                (minecraft, arguments) -> {
                    try {
                        return Tools.ok(String.join(", ", runtime.blueprints().names()));
                    } catch (IOException exception) {
                        return Tools.fail(exception.getMessage());
                    }
                });
        Tools.inWorld(runtime, "ai_blueprint_info", "Size, author, materials and what is missing for a blueprint",
                ToolSpec.schema("name!:string"), false, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> {
                    if (runtime.companion().player() == null) {
                        return ToolResult.fail("Call ai_spawn first");
                    }
                    return ToolResult.ok(Supplies.report(runtime.companion().player(), runtime.chestMemory(),
                            runtime.blueprints().load(Tools.text(arguments, "name"))));
                }));
        Tools.inWorld(runtime, "ai_blueprint_build", "Build a blueprint. where is text such as here, 10 blocks "
                + "in front, x y z, a saved place or at the portal; rotation is 0, 90, 180 or 270; level flattens the "
                + "ground first and waits for the owner to type /ia yes",
                ToolSpec.schema("name!:string", "where:string", "rotation:integer", "level:boolean"), true,
                Consent.COMPANION, (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> ToolResult.ok(
                        runtime.construction().prepare(server,
                                runtime.blueprints().load(Tools.text(arguments, "name")),
                                Anchor.parse(arguments.has("where") ? Tools.text(arguments, "where") : ""),
                                runtime.companion().triggers().places()
                                        .forWorld(server.getWorldData().getLevelName()),
                                arguments.has("rotation") ? Tools.integer(arguments, "rotation", 0) / 90 : null,
                                Tools.flag(arguments, "level")).getString())));
        Tools.inWorld(runtime, "ai_blueprint_resume", "Continue the unfinished building of this world",
                ToolSpec.schema(), true, Consent.COMPANION, (minecraft, arguments) -> CompanionTools.onServer(minecraft,
                        server -> ToolResult.ok(runtime.construction().resume(server, runtime.blueprints())
                                .getString())));
        Tools.inWorld(runtime, "ai_blueprint_check", "Compare a built area with a blueprint: missing, wrong, extra "
                + "and turned blocks. Without where it uses the last place this blueprint was built",
                ToolSpec.schema("name!:string", "where:string"), false, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> ToolResult.ok(
                        runtime.construction().check(server, runtime.blueprints(), Tools.text(arguments, "name"),
                                arguments.has("where") ? Optional.of(Anchor.parse(Tools.text(arguments, "where")))
                                        : Optional.empty(), runtime.companion().triggers().places()
                                        .forWorld(server.getWorldData().getLevelName())))));
        Tools.inWorld(runtime, "ai_blueprint_export", "Save the blocks between x1 y1 z1 and x2 y2 z2 as a "
                + "shareable .litematic blueprint", ToolSpec.schema("name!:string", "x1!:integer", "y1!:integer",
                "z1!:integer", "x2!:integer", "y2!:integer", "z2!:integer"), true, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> ToolResult.ok(
                        runtime.construction().export(server, runtime.blueprints(), Tools.text(arguments, "name"),
                                new BlockPos(Tools.integer(arguments, "x1", 0), Tools.integer(arguments, "y1", 0),
                                        Tools.integer(arguments, "z1", 0)),
                                new BlockPos(Tools.integer(arguments, "x2", 0), Tools.integer(arguments, "y2", 0),
                                        Tools.integer(arguments, "z2", 0))))));
        Tools.inWorld(runtime, "ai_blueprint_capture", "Save the building next to the owner as one of their named "
                + "houses: it finds the connected placed blocks, ignoring terrain and trees, and keeps every "
                + "orientation. name is optional, replace overwrites a house with that name. Then call "
                + "ai_blueprint_build with the returned file, where x y z and rotation 0 to rebuild it the same",
                ToolSpec.schema("name:string", "replace:boolean"), true, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> {
                    Construction.Captured captured = runtime.construction().capture(server, runtime.blueprints(),
                            arguments.has("name") ? Tools.text(arguments, "name") : "",
                            Tools.flag(arguments, "replace"));
                    return ToolResult.ok(captured.file() + ": " + captured.message().getString());
                }));
        Tools.inWorld(runtime, "ai_house_list", "The houses the owner saved, with size and block count",
                ToolSpec.schema(), false, Consent.COMPANION, (minecraft, arguments) -> CompanionTools.onServer(
                        minecraft, server -> ToolResult.ok(
                                runtime.construction().houses(runtime.blueprints()).getString())));
        Tools.inWorld(runtime, "ai_house_delete", "Delete a saved house, only when the owner asks. The file is kept "
                + "in the apagadas folder", ToolSpec.schema("name!:string"), true, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> ToolResult.ok(
                        runtime.construction().deleteHouse(runtime.blueprints(), Tools.text(arguments, "name"))
                                .getString())));
        Tools.inWorld(runtime, "ai_house_rename", "Rename a saved house; an existing one is never overwritten",
                ToolSpec.schema("name!:string", "to!:string"), true, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> ToolResult.ok(
                        runtime.construction().renameHouse(runtime.blueprints(), Tools.text(arguments, "name"),
                                Tools.text(arguments, "to")).getString())));
        Tools.add(runtime, "get_reference_image", "A picture the owner put in config/testmcp/references, to "
                + "build from. Without name it lists them. When the owner asks to build a picture: look at it, design "
                + "it with ai_blueprint_save, say what you had to guess, then call ai_blueprint_build",
                ToolSpec.schema("name:string"), false, Consent.COMPANION, (minecraft, arguments) -> {
                    ReferenceImages images = new ReferenceImages(runtime.configDirectory().resolve("references"));
                    try {
                        if (!arguments.has("name")) {
                            return Tools.ok(String.join(", ", images.names()));
                        }
                        String name = Tools.text(arguments, "name");
                        return Tools.done(ToolResult.image(name, images.png(name)));
                    } catch (IOException exception) {
                        return Tools.fail(exception.getMessage());
                    }
                });
        Tools.inWorld(runtime, "ai_banner_design", "Design a banner as close as Minecraft allows to a picture "
                + "or to your own drawing, and save it as blueprint banner_<name>. A picture is matched by the shapes of its "
                + "colour areas, without you having to look at it: use base and patterns only if the preview is "
                + "clearly off. Give image, a file from "
                + "get_reference_image, or palette and rows, or, when you already know the patterns, base and "
                + "patterns, a list such as white skull applied in order (names: stripe_top, stripe_bottom, "
                + "stripe_left, stripe_right, stripe_center, stripe_middle, cross, straight_cross, circle, rhombus, "
                + "border, curly_border, bricks, gradient, gradient_up, half_horizontal, half_vertical, "
                + "diagonal_left, diagonal_right, triangle_top, triangle_bottom, skull, creeper, flower, globe, "
                + "piglin, flow, guster, mojang). palette maps one character to a dye colour such as "
                + "black, rows go top to bottom, 20 wide and 40 tall is the banner size. layers limits the patterns "
                + "(6 in survival, 16 in creative). only_owned uses just the dyes in the inventory and known chests. "
                + "The answer shows the drawing on the left and the result on the right: check it, tell the owner "
                + "how close it is, then call ai_blueprint_build with the returned file",
                ToolSpec.schema("name!:string", "image:string", "palette:object", "rows:array", "base:string", "patterns:array", "layers:integer",
                        "only_owned:boolean"), true, Consent.COMPANION,
                (minecraft, arguments) -> CompanionTools.onServer(minecraft, server -> {
                    if (runtime.companion().player() == null) {
                        return ToolResult.fail("Call ai_spawn first");
                    }
                    String file = BannerStudio.PREFIX + Tools.text(arguments, "name");
                    ReferenceImages images = new ReferenceImages(runtime.configDirectory().resolve("references"));
                    try {
                        if (arguments.has("patterns") || arguments.has("base")) {
                            List<String> patterns = arguments.has("patterns") ? arguments.getAsJsonArray("patterns")
                                    .asList().stream().map(JsonElement::getAsString).toList() : List.of();
                            BannerStudio.Result composed = BannerStudio.compose(runtime.companion().player(),
                                    Tools.text(arguments, "base"), patterns);
                            runtime.construction().save(runtime.blueprints(), file, composed.schematic());
                            return ToolResult.image(file + ".litematic: " + composed.report(), composed.preview());
                        }
                        Optional<BufferedImage> picture = arguments.has("image")
                                ? Optional.of(images.image(Tools.text(arguments, "image"))) : Optional.empty();
                        int[] target = picture.isPresent() ? BannerArt.picture(picture.get())
                                : BannerArt.drawing(arguments.getAsJsonObject("palette"),
                                        arguments.getAsJsonArray("rows"), BannerStudio.colors());
                        BannerStudio.Result result = BannerStudio.design(runtime.companion().player(),
                                runtime.chestMemory(), target, picture, Tools.integer(arguments, "layers", 6),
                                Tools.flag(arguments, "only_owned"));
                        runtime.construction().save(runtime.blueprints(), file, result.schematic());
                        return ToolResult.image(file + ".litematic: " + result.report(), result.preview());
                    } catch (IOException exception) {
                        return ToolResult.fail(exception.getMessage());
                    }
                }));
        Tools.inWorld(runtime, "ai_blueprint_save", "Create a blueprint, for example from a picture. palette maps "
                + "one character to a block state such as oak_stairs[facing=north]. layers go from the ground up, "
                + "each a list of rows from north to south, each row a string from west to east; . is air. The front "
                + "with the door faces south", ToolSpec.schema("name!:string", "palette!:object", "layers!:array"),
                true, Consent.COMPANION, (minecraft, arguments) -> CompanionTools.onServer(minecraft,
                        server -> ToolResult.ok(runtime.construction().save(runtime.blueprints(),
                                Tools.text(arguments, "name"), LayeredBlueprint.parse("TestMCP agent",
                                        arguments.getAsJsonObject("palette"),
                                        arguments.getAsJsonArray("layers"))))));
    }
}
