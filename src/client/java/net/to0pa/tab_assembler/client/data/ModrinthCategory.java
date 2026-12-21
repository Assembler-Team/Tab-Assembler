package net.to0pa.tab_assembler.client.data;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Official Modrinth mod category tags ordered by creative-tab specificity.
 * Non-content tags (library, optimization) are intentionally excluded so content mods
 * land in meaningful creative tab groups.
 */
public enum ModrinthCategory {
    WORLDGEN("worldgen", "Worldgen", "oak_sapling", 0x2E7D32),
    TECHNOLOGY("technology", "Technology", "redstone", 0xC0392B),
    MAGIC("magic", "Magic", "enchanting_table", 0x8E44AD),
    DECORATION("decoration", "Decoration", "lantern", 0xD65DB1),
    FOOD("food", "Food", "apple", 0xD9534F),
    EQUIPMENT("equipment", "Equipment", "diamond_chestplate", 0x5B7C99),
    MOBS("mobs", "Mobs", "bone", 0x7D9B3A),
    STORAGE("storage", "Storage", "barrel", 0xA66E38),
    TRANSPORTATION("transportation", "Transportation", "minecart", 0x2E86AB),
    ADVENTURE("adventure", "Adventure", "filled_map", 0xC97A2B),
    ECONOMY("economy", "Economy", "emerald", 0x27AE60),
    GAME_MECHANICS("game-mechanics", "Mechanics", "comparator", 0xB7410E),
    MINIGAME("minigame", "Minigame", "target", 0xE67E22),
    SOCIAL("social", "Social", "writable_book", 0x3498DB),
    MANAGEMENT("management", "Management", "lectern", 0x5D6D7E),
    UTILITY("utility", "Utility", "crafting_table", 0x7F8C8D),
    CURSED("cursed", "Cursed", "carved_pumpkin", 0x6C3483);

    private final String slug;
    private final String fallbackName;
    private final ResourceLocation iconItem;
    private final int color;

    ModrinthCategory(String slug, String fallbackName, String iconPath, int color) {
        this.slug = slug;
        this.fallbackName = fallbackName;
        this.iconItem = ResourceLocation.fromNamespaceAndPath("minecraft", iconPath);
        this.color = color;
    }

    public String slug() {
        return slug;
    }

    public String groupId() {
        return "modrinth_" + slug.replace('-', '_');
    }

    public String displayName() {
        String key = "tab_assembler.group.modrinth." + slug.replace('-', '_');
        return I18n.exists(key) ? I18n.get(key) : fallbackName;
    }

    public ResourceLocation iconItem() {
        return iconItem;
    }

    public int color() {
        return color;
    }

    public TabGroup createGroup(List<ResourceLocation> tabs) {
        return new TabGroup(groupId(), displayName(), iconItem, color, tabs);
    }

    public static @Nullable ModrinthCategory pickBest(ModrinthTagResolver.@Nullable ModrinthProjectTags tags) {
        if (tags == null || tags.isEmpty()) {
            return null;
        }
        ModrinthCategory primary = pickBest(tags.primary());
        return primary != null ? primary : pickBest(tags.additional());
    }

    public static @Nullable ModrinthCategory pickBest(Collection<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            return null;
        }
        for (ModrinthCategory candidate : values()) {
            for (String raw : rawTags) {
                if (candidate.slug.equals(raw.toLowerCase(Locale.ROOT))) {
                    return candidate;
                }
            }
        }
        return null;
    }
}
