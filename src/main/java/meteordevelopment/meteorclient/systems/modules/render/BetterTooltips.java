/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.systems.modules.render;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import meteordevelopment.meteorclient.events.game.ItemStackTooltipEvent;
import meteordevelopment.meteorclient.events.render.TooltipDataEvent;
import meteordevelopment.meteorclient.mixin.EntityAccessor;
import meteordevelopment.meteorclient.mixin.EntityBucketItemAccessor;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.misc.ByteCountDataOutput;
import meteordevelopment.meteorclient.utils.misc.Keybind;
import meteordevelopment.meteorclient.utils.player.EChestMemory;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.tooltip.*;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.component.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.BannerPatternItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.component.SuspiciousStewEffects.Entry;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.saveddata.maps.MapId;
import java.util.Comparator;
import java.util.List;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT;

public class BetterTooltips extends Module {

    public static final Color ECHEST_COLOR = new Color(0, 50, 50);

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final SettingGroup sgPreviews = settings.createGroup("Previews");

    private final SettingGroup sgOther = settings.createGroup("Other");

    private final SettingGroup sgHideFlags = settings.createGroup("Hide Flags");

    // General
    private final Setting<DisplayWhen> displayWhen = sgGeneral.add(new EnumSetting.Builder<DisplayWhen>().name("display-when").description("When to display previews.").defaultValue(DisplayWhen.Keybind).onChanged(value -> updateTooltips = true).build());

    private final Setting<Keybind> keybind = sgGeneral.add(new KeybindSetting.Builder().name("keybind").description("The bind for keybind mode.").defaultValue(Keybind.fromKey(GLFW_KEY_LEFT_ALT)).visible(() -> displayWhen.get() == DisplayWhen.Keybind).onChanged(value -> updateTooltips = true).build());

    private final Setting<Boolean> middleClickOpen = sgGeneral.add(new BoolSetting.Builder().name("middle-click-open").description("Opens a GUI window with the inventory of the storage block or book when you middle click the item.").defaultValue(true).build());

    private final Setting<Boolean> pauseInCreative = sgGeneral.add(new BoolSetting.Builder().name("pause-in-creative").description("Pauses middle click open while the player is in creative mode.").defaultValue(true).visible(middleClickOpen::get).build());

    // Previews
    private final Setting<Boolean> shulkers = sgPreviews.add(new BoolSetting.Builder().name("containers").description("Shows a preview of a containers when hovering over it in an inventory.").defaultValue(true).onChanged(value -> updateTooltips = true).build());

    private final Setting<Boolean> shulkerCompactTooltip = sgPreviews.add(new BoolSetting.Builder().name("compact-shulker-tooltip").description("Compacts the lines of the shulker tooltip.").defaultValue(true).build());

    public final Setting<Boolean> echest = sgPreviews.add(new BoolSetting.Builder().name("echests").description("Shows a preview of your echest when hovering over it in an inventory.").defaultValue(true).onChanged(value -> updateTooltips = true).build());

    private final Setting<Boolean> maps = sgPreviews.add(new BoolSetting.Builder().name("maps").description("Shows a preview of a map when hovering over it in an inventory.").defaultValue(true).onChanged(value -> updateTooltips = true).build());

    public final Setting<Double> mapsScale = sgPreviews.add(new DoubleSetting.Builder().name("map-scale").description("The scale of the map preview.").defaultValue(1).min(0.001).sliderMax(1).visible(maps::get).build());

    private final Setting<Boolean> books = sgPreviews.add(new BoolSetting.Builder().name("books").description("Shows contents of a book when hovering over it in an inventory.").defaultValue(true).onChanged(value -> updateTooltips = true).build());

    private final Setting<Boolean> banners = sgPreviews.add(new BoolSetting.Builder().name("banners").description("Shows banners' patterns when hovering over it in an inventory. Also works with shields.").defaultValue(true).onChanged(value -> updateTooltips = true).build());

    private final Setting<Boolean> entitiesInBuckets = sgPreviews.add(new BoolSetting.Builder().name("entities-in-buckets").description("Shows entities in buckets when hovering over it in an inventory.").defaultValue(true).onChanged(value -> updateTooltips = true).build());

    // Extras
    public final Setting<Boolean> byteSize = sgOther.add(new BoolSetting.Builder().name("byte-size").description("Displays an item's size in bytes in the tooltip.").defaultValue(true).onChanged(value -> updateTooltips = true).build());

    private final Setting<Boolean> statusEffects = sgOther.add(new BoolSetting.Builder().name("status-effects").description("Adds list of status effects to tooltips of food items.").defaultValue(true).onChanged(value -> updateTooltips = true).build());

    private final Setting<Boolean> beehive = sgOther.add(new BoolSetting.Builder().name("beehive").description("Displays information about a beehive or bee nest.").defaultValue(true).onChanged(value -> updateTooltips = true).build());

    //Hide flags
    public final Setting<Boolean> tooltip = sgHideFlags.add(new BoolSetting.Builder().name("tooltip").description("Show the tooltip when it's hidden.").defaultValue(false).build());

    public final Setting<Boolean> enchantments = sgHideFlags.add(new BoolSetting.Builder().name("enchantments").description("Show enchantments when it's hidden.").defaultValue(false).build());

    public final Setting<Boolean> modifiers = sgHideFlags.add(new BoolSetting.Builder().name("modifiers").description("Show item modifiers when it's hidden.").defaultValue(false).build());

    public final Setting<Boolean> unbreakable = sgHideFlags.add(new BoolSetting.Builder().name("unbreakable").description("Show \"Unbreakable\" tag when it's hidden.").defaultValue(false).build());

    public final Setting<Boolean> canDestroy = sgHideFlags.add(new BoolSetting.Builder().name("can-destroy").description("Show \"CanDestroy\" tag when it's hidden.").defaultValue(false).build());

    public final Setting<Boolean> canPlaceOn = sgHideFlags.add(new BoolSetting.Builder().name("can-place-on").description("Show \"CanPlaceOn\" tag when it's hidden.").defaultValue(false).build());

    public final Setting<Boolean> additional = sgHideFlags.add(new BoolSetting.Builder().name("additional").description("Show potion effects, firework status, book author, etc when it's hidden.").defaultValue(false).build());

    public final Setting<Boolean> dye = sgHideFlags.add(new BoolSetting.Builder().name("dye").description("Show dyed item tags when it's hidden.").defaultValue(false).build());

    public final Setting<Boolean> upgrades = sgHideFlags.add(new BoolSetting.Builder().name("armor-trim").description("Show armor trims when it's hidden.").defaultValue(false).build());

    private boolean updateTooltips = false;

    private static final ItemStack[] ITEMS = new ItemStack[27];

    public BetterTooltips() {
        super(Categories.Render, "better-tooltips", "Displays more useful tooltips for certain items.");
    }

    @EventHandler
    private void appendTooltip(ItemStackTooltipEvent event) {
        // Hide hidden (empty) tooltips unless the tooltip hide flag setting is true.
        if (!tooltip.get() && event.list().isEmpty()) {
            // Hold-to-preview tooltip text is always added when needed.
            appendPreviewTooltipText(event, false);
            return;
        }
        // Status effects
        if (statusEffects.get()) {
            if (event.itemStack().getItem() == Items.SUSPICIOUS_STEW) {
                SuspiciousStewEffects stewEffectsComponent = event.itemStack().get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
                if (stewEffectsComponent != null) {
                    for (Entry effectTag : stewEffectsComponent.effects()) {
                        MobEffectInstance effect = new MobEffectInstance(effectTag.effect(), effectTag.duration(), 0);
                        event.appendStart(getStatusText(effect));
                    }
                }
            } else {
                FoodProperties food = event.itemStack().get(DataComponents.FOOD);
                if (food != null) {
                    food.effects().forEach(e -> event.appendStart(getStatusText(e.effect())));
                }
            }
        }
        //Beehive
        if (beehive.get()) {
            if (event.itemStack().getItem() == Items.BEEHIVE || event.itemStack().getItem() == Items.BEE_NEST) {
                BlockItemStateProperties blockStateComponent = event.itemStack().get(DataComponents.BLOCK_STATE);
                if (blockStateComponent != null) {
                    String level = blockStateComponent.properties().get("honey_level");
                    event.appendStart(Component.literal(String.format("%sHoney level: %s%s%s.", ChatFormatting.GRAY, ChatFormatting.YELLOW, level, ChatFormatting.GRAY)));
                }
                List<BeehiveBlockEntity.Occupant> bees = event.itemStack().get(DataComponents.BEES);
                if (bees != null) {
                    event.appendStart(Component.literal(String.format("%sBees: %s%d%s.", ChatFormatting.GRAY, ChatFormatting.YELLOW, bees.size(), ChatFormatting.GRAY)));
                }
            }
        }
        // Item size tooltip
        if (byteSize.get()) {
            try {
                event.itemStack().save(mc.player.registryAccess()).write(ByteCountDataOutput.INSTANCE);
                int byteCount = ByteCountDataOutput.INSTANCE.getCount();
                String count;
                ByteCountDataOutput.INSTANCE.reset();
                if (byteCount >= 1024)
                    count = String.format("%.2f kb", byteCount / (float) 1024);
                else
                    count = String.format("%d bytes", byteCount);
                event.appendEnd(Component.literal(count).withStyle(ChatFormatting.GRAY));
            } catch (Exception e) {
                event.appendEnd(Component.literal("Error getting bytes.").withStyle(ChatFormatting.RED));
            }
        }
        // Hold to preview tooltip
        appendPreviewTooltipText(event, true);
    }

    @EventHandler
    private void getTooltipData(TooltipDataEvent event) {
        // Container preview
        if (previewShulkers() && Utils.hasItems(event.itemStack)) {
            Utils.getItemsInContainerItem(event.itemStack, ITEMS);
            event.tooltipData = new ContainerTooltipComponent(ITEMS, Utils.getShulkerColor(event.itemStack));
        } else // EChest preview
        if (event.itemStack.getItem() == Items.ENDER_CHEST && previewEChest()) {
            event.tooltipData = EChestMemory.isKnown() ? new ContainerTooltipComponent(EChestMemory.ITEMS.toArray(new ItemStack[27]), ECHEST_COLOR) : new TextTooltipComponent(Component.literal("Unknown ender chest inventory.").withStyle(ChatFormatting.DARK_RED));
        } else // Map preview
        if (event.itemStack.getItem() == Items.FILLED_MAP && previewMaps()) {
            MapId mapIdComponent = event.itemStack.get(DataComponents.MAP_ID);
            if (mapIdComponent != null)
                event.tooltipData = new MapTooltipComponent(mapIdComponent.id());
        } else // Book preview
        if ((event.itemStack.getItem() == Items.WRITABLE_BOOK || event.itemStack.getItem() == Items.WRITTEN_BOOK) && previewBooks()) {
            Component page = getFirstPage(event.itemStack);
            if (page != null)
                event.tooltipData = new BookTooltipComponent(page);
        } else // Banner preview
        if (event.itemStack.getItem() instanceof BannerItem && previewBanners()) {
            event.tooltipData = new BannerTooltipComponent(event.itemStack);
        } else if (event.itemStack.getItem() instanceof BannerPatternItem bannerPatternItem && previewBanners()) {
            event.tooltipData = new BannerTooltipComponent(DyeColor.GRAY, createBannerPatternsComponent(bannerPatternItem));
        } else if (event.itemStack.getItem() == Items.SHIELD && previewBanners()) {
            if (event.itemStack.get(DataComponents.BASE_COLOR) != null || !event.itemStack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty()) {
                event.tooltipData = createBannerFromShield(event.itemStack);
            }
        } else // Fish peek
        if (event.itemStack.getItem() instanceof MobBucketItem bucketItem && previewEntities()) {
            EntityType<?> type = ((EntityBucketItemAccessor) bucketItem).getEntityType();
            Entity entity = type.create(mc.level);
            if (entity != null) {
                ((Bucketable) entity).loadFromBucketTag(event.itemStack.get(DataComponents.BUCKET_ENTITY_DATA).copyTag());
                ((EntityAccessor) entity).setInWater(true);
                event.tooltipData = new EntityTooltipComponent(entity);
            }
        }
    }

    public void applyCompactShulkerTooltip(ItemStack shulkerItem, List<Component> tooltip) {
        if (shulkerItem.has(DataComponents.CONTAINER_LOOT)) {
            tooltip.add(Component.literal("???????"));
        }
        if (Utils.hasItems(shulkerItem)) {
            Utils.getItemsInContainerItem(shulkerItem, ITEMS);
            Object2IntMap<Item> counts = new Object2IntOpenHashMap<>();
            for (ItemStack item : ITEMS) {
                if (item.isEmpty())
                    continue;
                int count = counts.getInt(item.getItem());
                counts.put(item.getItem(), count + item.getCount());
            }
            counts.keySet().stream().sorted(Comparator.comparingInt(value -> -counts.getInt(value))).limit(5).forEach(item -> {
                MutableComponent mutableText = item.getDescription().plainCopy();
                mutableText.append(Component.literal(" x").append(String.valueOf(counts.getInt(item))).withStyle(ChatFormatting.GRAY));
                tooltip.add(mutableText);
            });
            if (counts.size() > 5) {
                tooltip.add((Component.translatable("container.shulkerBox.more", counts.size() - 5)).withStyle(ChatFormatting.ITALIC));
            }
        }
    }

    private void appendPreviewTooltipText(ItemStackTooltipEvent event, boolean spacer) {
        if (!isPressed() && (shulkers.get() && Utils.hasItems(event.itemStack()) || (event.itemStack().getItem() == Items.ENDER_CHEST && echest.get()) || (event.itemStack().getItem() == Items.FILLED_MAP && maps.get()) || (event.itemStack().getItem() == Items.WRITABLE_BOOK && books.get()) || (event.itemStack().getItem() == Items.WRITTEN_BOOK && books.get()) || (event.itemStack().getItem() instanceof MobBucketItem && entitiesInBuckets.get()) || (event.itemStack().getItem() instanceof BannerItem && banners.get()) || (event.itemStack().getItem() instanceof BannerPatternItem && banners.get()) || (event.itemStack().getItem() == Items.SHIELD && banners.get()))) {
            // we don't want to add the spacer if the tooltip is hidden
            if (spacer)
                event.appendEnd(Component.literal(""));
            event.appendEnd(Component.literal("Hold " + ChatFormatting.YELLOW + keybind + ChatFormatting.RESET + " to preview"));
        }
    }

    private MutableComponent getStatusText(MobEffectInstance effect) {
        MutableComponent text = Component.translatable(effect.getDescriptionId());
        if (effect.getAmplifier() != 0) {
            text.append(String.format(" %d (%s)", effect.getAmplifier() + 1, MobEffectUtil.formatDuration(effect, 1, mc.level.tickRateManager().tickrate()).getString()));
        } else {
            text.append(String.format(" (%s)", MobEffectUtil.formatDuration(effect, 1, mc.level.tickRateManager().tickrate()).getString()));
        }
        if (effect.getEffect().value().isBeneficial())
            return text.withStyle(ChatFormatting.BLUE);
        return text.withStyle(ChatFormatting.RED);
    }

    private Component getFirstPage(ItemStack bookItem) {
        if (bookItem.get(DataComponents.WRITABLE_BOOK_CONTENT) != null) {
            List<Filterable<String>> pages = bookItem.get(DataComponents.WRITABLE_BOOK_CONTENT).pages();
            if (pages.isEmpty())
                return null;
            return Component.literal(pages.getFirst().get(false));
        } else if (bookItem.get(DataComponents.WRITTEN_BOOK_CONTENT) != null) {
            List<Filterable<Component>> pages = bookItem.get(DataComponents.WRITTEN_BOOK_CONTENT).pages();
            if (pages.isEmpty())
                return null;
            return pages.getFirst().get(false);
        }
        return null;
    }

    private BannerPatternLayers createBannerPatternsComponent(BannerPatternItem item) {
        // I can't imagine getting the banner pattern from a banner pattern item would fail without some serious messing around
        return new BannerPatternLayers.Builder().add(mc.player.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN).getOrThrow(item.getBannerPattern()).get(0), DyeColor.WHITE).build();
    }

    private BannerTooltipComponent createBannerFromShield(ItemStack shieldItem) {
        DyeColor dyeColor2 = shieldItem.getOrDefault(DataComponents.BASE_COLOR, DyeColor.WHITE);
        BannerPatternLayers bannerPatternsComponent = shieldItem.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
        return new BannerTooltipComponent(dyeColor2, bannerPatternsComponent);
    }

    public boolean middleClickOpen() {
        return (isActive() && middleClickOpen.get()) && (!pauseInCreative.get() || !mc.player.hasInfiniteMaterials());
    }

    public boolean previewShulkers() {
        return isActive() && isPressed() && shulkers.get();
    }

    public boolean shulkerCompactTooltip() {
        return isActive() && shulkerCompactTooltip.get();
    }

    private boolean previewEChest() {
        return isPressed() && echest.get();
    }

    private boolean previewMaps() {
        return isPressed() && maps.get();
    }

    private boolean previewBooks() {
        return isPressed() && books.get();
    }

    private boolean previewBanners() {
        return isPressed() && banners.get();
    }

    private boolean previewEntities() {
        return isPressed() && entitiesInBuckets.get();
    }

    private boolean isPressed() {
        return (keybind.get().isPressed() && displayWhen.get() == DisplayWhen.Keybind) || displayWhen.get() == DisplayWhen.Always;
    }

    public boolean updateTooltips() {
        if (updateTooltips && isActive()) {
            updateTooltips = false;
            return true;
        }
        return false;
    }

    public enum DisplayWhen {

        Keybind, Always
    }
}
