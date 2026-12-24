package net.to0pa.tab_assembler.client.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class TabGroup {
    public static final int DEFAULT_VANILLA_COLOR = 0x1FA642;
    public static final int DEFAULT_MISC_COLOR = 0x3D71B8;
    public static final int DEFAULT_NEW_COLOR = 0xD9381E;
    public static final ResourceLocation DEFAULT_VANILLA_ICON = ResourceLocation.fromNamespaceAndPath("minecraft", "grass_block");
    public static final ResourceLocation DEFAULT_MISC_ICON = ResourceLocation.fromNamespaceAndPath("minecraft", "chest");
    public static final ResourceLocation DEFAULT_NEW_ICON = ResourceLocation.fromNamespaceAndPath("minecraft", "book");

    public static final Codec<Integer> HEX_COLOR_CODEC = Codec.either(Codec.STRING, Codec.INT).xmap(
            either -> either.map(TabGroup::parseHexColor, rgb -> rgb & 0xFFFFFF),
            color -> Either.left(formatHexColor(color))
    );

    private record Appearance(String name, ResourceLocation iconItem, int color) {
        static final MapCodec<Appearance> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("name").forGetter(Appearance::name),
                ResourceLocation.CODEC.optionalFieldOf("icon")
                        .xmap(opt -> opt.orElse(DEFAULT_MISC_ICON), Optional::of)
                        .forGetter(Appearance::iconItem),
                HEX_COLOR_CODEC.optionalFieldOf("color")
                        .xmap(opt -> opt.orElse(DEFAULT_VANILLA_COLOR), Optional::of)
                        .forGetter(Appearance::color)
        ).apply(instance, Appearance::new));
    }

    // The appearance is nested to keep the key order, see TabGroupConfig.CODEC
    public static final Codec<TabGroup> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(TabGroup::id),
            Appearance.MAP_CODEC.forGetter(group -> new Appearance(group.name, group.iconItem, group.color)),
            ResourceLocation.CODEC.listOf().optionalFieldOf("tabs")
                    .xmap(opt -> opt.orElse(List.of()), Optional::of)
                    .forGetter(TabGroup::tabs)
    ).apply(instance, (id, appearance, tabs) ->
            new TabGroup(id, appearance.name(), appearance.iconItem(), appearance.color(), tabs)));

    private final String id;
    private String name;
    private ResourceLocation iconItem;
    private int color;
    private final List<ResourceLocation> tabs;

    public TabGroup(String id, String name, ResourceLocation iconItem, int color, List<ResourceLocation> tabs) {
        this.id = id;
        this.name = name;
        this.iconItem = iconItem;
        this.color = color & 0xFFFFFF;
        this.tabs = new ArrayList<>(tabs);
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Component displayName() {
        if (name == null || name.isBlank()) {
            return Component.literal(id);
        }
        return Component.literal(name);
    }

    public ResourceLocation iconItem() {
        return iconItem;
    }

    public void setIconItem(ResourceLocation iconItem) {
        this.iconItem = iconItem;
    }

    public ItemStack iconStack() {
        return RegistryCompat.resolveItemStack(iconItem);
    }

    public int color() {
        return color;
    }

    public void setColor(int color) {
        this.color = color & 0xFFFFFF;
    }

    public List<ResourceLocation> tabs() {
        return tabs;
    }

    public TabGroup copy() {
        return new TabGroup(id, name, iconItem, color, new ArrayList<>(tabs));
    }

    public static int parseHexColor(String raw) {
        if (raw == null) {
            return DEFAULT_VANILLA_COLOR;
        }
        String cleaned = raw.trim();
        if (cleaned.startsWith("#")) {
            cleaned = cleaned.substring(1);
        }
        try {
            return Integer.parseInt(cleaned, 16) & 0xFFFFFF;
        } catch (NumberFormatException ignored) {
            return DEFAULT_VANILLA_COLOR;
        }
    }

    public static String formatHexColor(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    // Clamp colors darker than 70% dark (brightness V < 0.30) up to 70% dark (V = 0.30)
    // so tinted tab sprites never become flat black and always keep their shading and outline.
    public static int clampedTabColor(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        int minBrightness = Math.round(255.0F * 0.30F); // 77 (30% brightness = 70% dark)
        if (max >= minBrightness) {
            return rgb & 0xFFFFFF;
        }
        if (max == 0) {
            return (minBrightness << 16) | (minBrightness << 8) | minBrightness;
        }
        float scale = minBrightness / (float) max;
        int nr = Math.min(255, Math.round(r * scale));
        int ng = Math.min(255, Math.round(g * scale));
        int nb = Math.min(255, Math.round(b * scale));
        return (nr << 16) | (ng << 8) | nb;
    }
}
