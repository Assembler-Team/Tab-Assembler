package net.to0pa.tab_assembler.client.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

public final class CustomTab {
    public static final ResourceLocation DEFAULT_ICON =
            ResourceLocation.fromNamespaceAndPath("minecraft", "chest");
    public static final String DEFAULT_CATEGORY_NAME = "Category";
    public static final int GRID_COLS = 9;

    public record Entry(@Nullable ResourceLocation itemId, @Nullable String categoryName) {
        public static Entry item(ResourceLocation id) {
            return new Entry(id, null);
        }

        public static Entry category(String name) {
            return new Entry(null, name == null ? "" : name);
        }

        public boolean isCategory() {
            return categoryName != null;
        }

        public boolean isItem() {
            return itemId != null;
        }

        public String displayCategoryName() {
            return (categoryName == null || categoryName.isBlank()) ? DEFAULT_CATEGORY_NAME : categoryName;
        }
    }

    public record CategoryHeader(int entryIndex, String name, boolean collapsed) {
    }

    public record ResolvedGrid(List<ItemStack> displayItems, Map<Integer, CategoryHeader> categoryRows) {
    }

    private static final Codec<String> CATEGORY_OBJECT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("category").forGetter(Function.identity())
    ).apply(instance, Function.identity()));

    public static final Codec<Entry> ENTRY_CODEC = Codec.either(ResourceLocation.CODEC, CATEGORY_OBJECT_CODEC)
            .xmap(
                    either -> either.map(Entry::item, Entry::category),
                    entry -> entry.isCategory()
                            ? Either.right(entry.categoryName() != null ? entry.categoryName() : "")
                            : Either.left(entry.itemId())
            );

    public static final Codec<CustomTab> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("id").forGetter(CustomTab::id),
            Codec.STRING.fieldOf("name").forGetter(CustomTab::name),
            ResourceLocation.CODEC.optionalFieldOf("icon")
                    .xmap(opt -> opt.orElse(DEFAULT_ICON), Optional::of)
                    .forGetter(CustomTab::iconItem),
            ENTRY_CODEC.listOf().optionalFieldOf("items")
                    .xmap(opt -> opt.orElse(List.of()), Optional::of)
                    .forGetter(CustomTab::entries)
    ).apply(instance, CustomTab::new));

    private final ResourceLocation id;
    private String name;
    private ResourceLocation iconItem;
    private final List<Entry> entries;

    public CustomTab(ResourceLocation id, String name, ResourceLocation iconItem, List<Entry> entries) {
        this.id = id;
        this.name = name;
        this.iconItem = iconItem;
        this.entries = new ArrayList<>(entries);
    }

    public ResourceLocation id() {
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
            return Component.literal(id.getPath());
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

    public List<Entry> entries() {
        return entries;
    }

    public int itemCount() {
        int count = 0;
        for (Entry entry : entries) {
            if (entry.isItem()) {
                count++;
            }
        }
        return count;
    }

    public ResolvedGrid resolveGrid(Set<Integer> collapsedCategoryIndices) {
        List<ItemStack> stacks = new ArrayList<>();
        Map<Integer, CategoryHeader> categoryRows = new LinkedHashMap<>();
        int colInRow = 0;
        boolean sectionCollapsed = false;

        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (entry.isCategory()) {
                if (colInRow > 0) {
                    while (colInRow < GRID_COLS) {
                        stacks.add(ItemStack.EMPTY);
                        colInRow++;
                    }
                    colInRow = 0;
                }
                int rowIndex = stacks.size() / GRID_COLS;
                boolean collapsed = collapsedCategoryIndices.contains(i);
                categoryRows.put(rowIndex, new CategoryHeader(i, entry.displayCategoryName(), collapsed));
                for (int c = 0; c < GRID_COLS; c++) {
                    stacks.add(ItemStack.EMPTY);
                }
                sectionCollapsed = collapsed;
            } else if (!sectionCollapsed && entry.itemId() != null && RegistryCompat.itemExists(entry.itemId())) {
                ItemStack stack = RegistryCompat.resolveItemStack(entry.itemId());
                if (!stack.isEmpty()) {
                    stacks.add(stack);
                    colInRow = (colInRow + 1) % GRID_COLS;
                }
            }
        }
        return new ResolvedGrid(stacks, categoryRows);
    }

    public CustomTab copy() {
        return new CustomTab(id, name, iconItem, new ArrayList<>(entries));
    }
}
