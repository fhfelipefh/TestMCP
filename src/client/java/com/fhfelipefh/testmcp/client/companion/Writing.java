package com.fhfelipefh.testmcp.client.companion;

import com.fhfelipefh.testmcp.mcp.ToolResult;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.BaseCommandBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.phys.Vec3;

public final class Writing {

    private static final double REACH = 5.2;
    private static final int MAX_PAGES = 100;
    private static final int PAGE_LENGTH = 1023;
    private static final int TITLE_LENGTH = 15;

    private Writing() {
    }

    public static ToolResult book(AiPlayer player, List<String> pages, String title) {
        if (Hands.hold(player, Items.WRITABLE_BOOK) != null) {
            return ToolResult.fail("You need a book and quill");
        }
        if (pages.size() > MAX_PAGES || pages.stream().anyMatch(page -> page.length() > PAGE_LENGTH)) {
            return ToolResult.fail("Up to 100 pages of 1023 characters");
        }
        ItemStack held = player.getMainHandItem();
        if (title.isEmpty()) {
            held.set(DataComponents.WRITABLE_BOOK_CONTENT,
                    new WritableBookContent(pages.stream().map(Filterable::passThrough).toList()));
            return ToolResult.ok("Written, not signed");
        }
        if (title.length() > TITLE_LENGTH) {
            return ToolResult.fail("Titles have up to 15 characters");
        }
        ItemStack signed = held.transmuteCopy(Items.WRITTEN_BOOK);
        signed.remove(DataComponents.WRITABLE_BOOK_CONTENT);
        signed.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title),
                player.getGameProfile().name(), 0, pages.stream()
                .map(page -> Filterable.<Component>passThrough(Component.literal(page))).toList(), true));
        player.setItemInHand(InteractionHand.MAIN_HAND, signed);
        return ToolResult.ok("Signed " + title);
    }

    public static ToolResult command(AiPlayer player, boolean allowed, BlockPos pos, String command,
                                     boolean automatic) {
        if (!allowed || !player.gameMode.isCreative()) {
            return ToolResult.fail("Command blocks need the owner to have cheats on and you in creative mode");
        }
        if (player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > REACH) {
            return ToolResult.fail("Out of reach, use ai_goto first");
        }
        if (!(player.level().getBlockEntity(pos) instanceof CommandBlockEntity entity)) {
            return ToolResult.fail("No command block there");
        }
        program(player, entity, command, automatic);
        return ToolResult.ok("Command block set");
    }

    static void program(AiPlayer player, CommandBlockEntity entity, String command, boolean automatic) {
        BaseCommandBlock block = entity.getCommandBlock();
        block.setCommand(command);
        entity.setAutomatic(automatic);
        block.onUpdated(player.level());
        entity.setChanged();
    }
}
