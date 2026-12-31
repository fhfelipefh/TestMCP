package com.fhfelipefh.testmcp.client.companion;

import net.minecraft.world.Container;
import java.util.Comparator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import com.fhfelipefh.testmcp.blueprint.Decoration;
import com.fhfelipefh.testmcp.blueprint.Schematic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BannerPatternTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class Decorating {

    private static final int LOOM_LAYERS = 6;

    record Detail(BlockPos pos, BlockState wanted, Decoration decoration) {
    }

    private Decorating() {
    }

    static Decoration read(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            return new Decoration(side(sign.getText(SignTextSlot.FRONT)), side(sign.getText(SignTextSlot.BACK)),
                    sign.isWaxed(), List.of());
        }
        if (level.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
            List<Decoration.Layer> layers = banner.getPatterns().layers().stream()
                    .flatMap(layer -> layer.pattern().unwrapKey().stream()
                            .map(key -> new Decoration.Layer(key.identifier().toString(), layer.color().getName())))
                    .toList();
            return new Decoration(Decoration.Side.BLANK, Decoration.Side.BLANK, false, layers);
        }
        if (level.getBlockEntity(pos) instanceof CommandBlockEntity entity) {
            String command = entity.getCommandBlock().getCommand();
            return command.isEmpty() && !entity.isAutomatic() ? Decoration.NONE
                    : new Decoration(command, entity.isAutomatic());
        }
        if (level.getBlockEntity(pos) instanceof Container container) {
            List<Decoration.Stored> stored = new ArrayList<>();
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (!stack.isEmpty()) {
                    stored.add(new Decoration.Stored(slot, Items.id(stack.getItem()), stack.getCount()));
                }
            }
            return stored.isEmpty() ? Decoration.NONE : new Decoration(stored);
        }
        return Decoration.NONE;
    }

    private static Decoration.Side side(SignText text) {
        return new Decoration.Side(text.getMessages(false).stream().map(Component::getString).toList(),
                text.getColor().getName(), text.hasGlowingText());
    }

    static Optional<Item> bucket(BlockState state) {
        if (!(state.getBlock() instanceof LiquidBlock) || !state.getFluidState().isSource()) {
            return Optional.empty();
        }
        return Optional.of(Items.item(state.is(Blocks.LAVA) ? "lava_bucket" : "water_bucket"));
    }

    static boolean unfilled(ServerLevel level, BlockPos pos, BlockState wanted) {
        return bucket(wanted).isPresent() && !(level.getBlockState(pos).is(wanted.getBlock())
                && level.getFluidState(pos).isSource());
    }

    static List<Detail> fluids(ServerLevel level, Site site) {
        List<Detail> details = new ArrayList<>();
        for (Schematic.Voxel voxel : site.schematic().voxels()) {
            BlockPos pos = site.position(voxel);
            Blueprints.state(voxel.state()).filter(state -> unfilled(level, pos, state))
                    .ifPresent(state -> details.add(new Detail(pos, state, voxel.decoration())));
        }
        details.sort(Comparator.comparingInt(detail -> detail.pos().getY()));
        return details;
    }

    static boolean soaked(BlockState state) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED)
                && state.getValue(BlockStateProperties.WATERLOGGED);
    }

    static boolean dry(ServerLevel level, BlockPos pos, BlockState wanted) {
        return soaked(wanted) && !soaked(level.getBlockState(pos));
    }

    static boolean plain(ServerLevel level, BlockPos pos, Decoration wanted) {
        return !wanted.equals(Decoration.NONE) && !read(level, pos).equals(wanted);
    }

    static List<Detail> pending(ServerLevel level, Site site) {
        List<Detail> details = new ArrayList<>();
        for (Schematic.Voxel voxel : site.schematic().voxels()) {
            Optional<BlockState> state = Blueprints.state(voxel.state()).map(site::turned);
            BlockPos pos = site.position(voxel);
            if (state.isPresent() && level.getBlockState(pos).is(state.get().getBlock())
                    && (plain(level, pos, voxel.decoration()) || dry(level, pos, state.get()))) {
                details.add(new Detail(pos, state.get(), voxel.decoration()));
            }
        }
        return details;
    }

    static List<Detail> banners(ServerLevel level, Site site) {
        return pending(level, site).stream().filter(detail -> !detail.decoration().layers().isEmpty()
                && plain(level, detail.pos(), detail.decoration())).toList();
    }

    static List<BlockPos> soaking(ServerLevel level, Site site) {
        return pending(level, site).stream().filter(detail -> dry(level, detail.pos(), detail.wanted()))
                .map(Detail::pos).toList();
    }

    static Map<Item, Integer> needs(AiPlayer player, Site site) {
        Map<Item, Integer> needs = new LinkedHashMap<>();
        for (Detail detail : pending(player.level(), site)) {
            if (plain(player.level(), detail.pos(), detail.decoration())) {
                if (detail.decoration().contents().isEmpty()) {
                    detail.decoration().materials().forEach((id, count) ->
                            needs.merge(Items.item(id), count, Integer::sum));
                }
                detail.decoration().layers().forEach(layer -> pattern(player.level(), layer)
                        .flatMap(Decorating::patternItem).ifPresent(item -> needs.put(item, 1)));
            }
        }
        int water = soaking(player.level(), site).size();
        for (Detail detail : fluids(player.level(), site)) {
            if (detail.wanted().is(Blocks.LAVA)) {
                needs.merge(Items.item("lava_bucket"), 1, Integer::sum);
            } else {
                water++;
            }
        }
        if (water > 0 && !BucketTask.reservoir(player)) {
            needs.put(Items.item("water_bucket"), water);
        } else if (water > 0 && Items.count(player, Items.item("water_bucket")) == 0) {
            needs.put(Items.item("bucket"), 1);
        }
        return needs;
    }

    static void signs(AiPlayer player, Site site, Set<String> skipped) {
        for (Detail detail : pending(player.level(), site)) {
            if (player.level().getBlockEntity(detail.pos()) instanceof SignBlockEntity sign) {
                write(player, sign, detail.decoration(), skipped);
            }
        }
    }

    static void weave(AiPlayer player, Site site, Set<String> skipped) {
        for (Detail detail : banners(player.level(), site)) {
            if (player.level().getBlockEntity(detail.pos()) instanceof BannerBlockEntity banner) {
                weave(player, banner, detail.decoration().layers(), skipped);
            }
        }
    }

    static void stock(AiPlayer player, Site site, Set<String> skipped) {
        for (Detail detail : pending(player.level(), site)) {
            if (player.level().getBlockEntity(detail.pos()) instanceof Container container) {
                detail.decoration().contents().forEach(stored -> stock(player, container, stored, skipped));
                container.setChanged();
            }
        }
    }

    private static void stock(AiPlayer player, Container container, Decoration.Stored stored,
                              Set<String> skipped) {
        if (stored.slot() >= container.getContainerSize()) {
            return;
        }
        Item item = Items.item(stored.item());
        ItemStack present = container.getItem(stored.slot());
        if (!present.isEmpty() && present.getItem() != item) {
            skipped.add(stored.item() + ", slot taken");
            return;
        }
        int missing = stored.count() - present.getCount();
        if (player.gameMode.isCreative()) {
            if (missing > 0) {
                container.setItem(stored.slot(), new ItemStack(item, stored.count()));
            }
            return;
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize() && missing > 0; slot++) {
            ItemStack carried = player.getInventory().getItem(slot);
            ItemStack there = container.getItem(stored.slot());
            if (carried.getItem() != item || !there.isEmpty() && !ItemStack.isSameItemSameComponents(there, carried)
                    || !container.canPlaceItem(stored.slot(), carried)) {
                continue;
            }
            int moved = Math.min(missing, carried.getCount());
            container.setItem(stored.slot(), carried.copyWithCount(there.getCount() + moved));
            carried.shrink(moved);
            missing -= moved;
        }
        if (missing > 0) {
            skipped.add(stored.item() + " x" + missing);
        }
    }

    private static void write(AiPlayer player, SignBlockEntity sign, Decoration wanted, Set<String> skipped) {
        for (SignTextSlot slot : SignTextSlot.values()) {
            Decoration.Side side = slot == SignTextSlot.FRONT ? wanted.front() : wanted.back();
            if (side.equals(side(sign.getText(slot)))) {
                continue;
            }
            List<Component> lines = side.lines().stream().<Component>map(Component::literal).toList();
            DyeColor color = side.written() && !side.color().equals(Decoration.PLAIN_COLOR)
                    && spend(player, Decoration.dye(side.color()), skipped)
                    ? DyeColor.byName(side.color(), DyeColor.BLACK) : DyeColor.BLACK;
            boolean glowing = side.written() && side.glowing()
                    && spend(player, "minecraft:glow_ink_sac", skipped);
            sign.setText(new SignText(lines, lines, color, glowing), slot);
        }
        if (wanted.waxed() && !sign.isWaxed() && spend(player, "minecraft:honeycomb", skipped)) {
            sign.setWaxed(true);
        }
    }

    private static void weave(AiPlayer player, BannerBlockEntity banner, List<Decoration.Layer> wanted,
                              Set<String> skipped) {
        boolean creative = player.gameMode.isCreative();
        List<BannerPatternLayers.Layer> layers = new ArrayList<>();
        Map<Item, Integer> dyes = new LinkedHashMap<>();
        for (Decoration.Layer layer : wanted) {
            Optional<Holder<BannerPattern>> pattern = pattern(player.level(), layer);
            if (pattern.isEmpty()) {
                skipped.add(layer.pattern());
                return;
            }
            Optional<Item> template = patternItem(pattern.get());
            if (!creative && template.isPresent() && Items.count(player, template.get()) == 0) {
                skipped.add(Items.id(template.get()));
                return;
            }
            dyes.merge(Items.item(Decoration.dye(layer.color())), 1, Integer::sum);
            layers.add(new BannerPatternLayers.Layer(pattern.get(), DyeColor.byName(layer.color(), DyeColor.WHITE)));
        }
        if (!creative) {
            if (layers.size() > LOOM_LAYERS) {
                skipped.add("banner patterns over " + LOOM_LAYERS + " layers");
                return;
            }
            List<String> short_ = dyes.entrySet().stream()
                    .filter(entry -> Items.count(player, entry.getKey()) < entry.getValue())
                    .map(entry -> Items.id(entry.getKey())).toList();
            if (!short_.isEmpty()) {
                skipped.addAll(short_);
                return;
            }
            dyes.forEach((dye, count) -> {
                for (int used = 0; used < count; used++) {
                    spend(player, Items.id(dye), skipped);
                }
            });
        }
        ItemStack design = banner.getItem();
        design.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers(layers));
        banner.applyComponentsFromItemStack(design);
        banner.setChanged();
        player.level().sendBlockUpdated(banner.getBlockPos(), banner.getBlockState(), banner.getBlockState(), 3);
    }

    static void pour(AiPlayer player, BlockPos pos, Item bucket, Set<String> skipped) {
        boolean creative = player.gameMode.isCreative();
        if (!creative && !Items.hold(player, stack -> stack.is(holder -> holder.value() == bucket))) {
            skipped.add(Items.id(bucket));
            return;
        }
        boolean poured = ((BucketItem) bucket).emptyContents(player, player.level(), pos, null);
        if (!poured) {
            skipped.add(Items.id(bucket) + " at " + pos.toShortString());
        } else if (!creative) {
            player.setItemInHand(InteractionHand.MAIN_HAND,
                    BucketItem.getEmptySuccessItem(player.getMainHandItem(), player));
        }
    }

    static void program(AiPlayer player, Site site, Set<String> skipped) {
        ServerPlayer owner = Companion.owner(player.level().getServer());
        boolean allowed = owner != null && owner.canUseGameMasterBlocks() && player.gameMode.isCreative();
        for (Detail detail : pending(player.level(), site)) {
            if (player.level().getBlockEntity(detail.pos()) instanceof CommandBlockEntity entity
                    && plain(player.level(), detail.pos(), detail.decoration())) {
                if (allowed) {
                    Writing.program(player, entity, detail.decoration().command(), detail.decoration().automatic());
                } else {
                    skipped.add("command block text, it needs the owner's cheats and me in creative");
                }
            }
        }
    }

    private static boolean spend(AiPlayer player, String id, Set<String> skipped) {
        if (player.gameMode.isCreative()) {
            return true;
        }
        Item item = Items.item(id);
        if (!Items.hold(player, stack -> stack.is(holder -> holder.value() == item))) {
            skipped.add(id);
            return false;
        }
        player.getMainHandItem().shrink(1);
        return true;
    }

    private static Optional<Holder<BannerPattern>> pattern(ServerLevel level, Decoration.Layer layer) {
        return level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN)
                .get(Identifier.parse(layer.pattern())).map(holder -> holder);
    }

    static Optional<Item> patternItem(Holder<BannerPattern> pattern) {
        if (pattern.is(BannerPatternTags.NO_ITEM_REQUIRED)) {
            return Optional.empty();
        }
        return BuiltInRegistries.ITEM.stream().filter(item -> {
            var provided = item.components().get(DataComponents.PROVIDES_BANNER_PATTERNS);
            return provided != null && provided.contains(pattern);
        }).findFirst();
    }
}
