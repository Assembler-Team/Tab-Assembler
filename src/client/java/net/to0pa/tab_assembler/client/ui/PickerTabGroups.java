package net.to0pa.tab_assembler.client.ui;

import com.macuguita.assembler_core.client.api.render.ImGuiItems;
import com.macuguita.assembler_core.client.api.render.ImGuiSprite;
import com.macuguita.assembler_core.client.api.widget.ImGuiWidgets;
import com.macuguita.imgui.ImDrawList;
import com.macuguita.imgui.ImGui;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.to0pa.tab_assembler.TabAssembler;
import net.to0pa.tab_assembler.client.data.RegistryCompat;
import net.to0pa.tab_assembler.client.data.TabGroup;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

public final class PickerTabGroups {
    private static final int SELECTED_BORDER = 0xFFFFFFFF;
    private static final int HOVER_BORDER = 0x80FFFFFF;

    private static @Nullable String lastOpenItemGroupId;
    private static @Nullable String lastOpenBlockGroupId;
    private static final Map<String, ResourceLocation> LAST_ITEM_TAB_PER_GROUP = new HashMap<>();
    private static final Map<String, ResourceLocation> LAST_BLOCK_TAB_PER_GROUP = new HashMap<>();

    public record Folder(TabGroup group, List<CreativeModeTab> creativeTabs, List<Integer> tabIndices) {
        public boolean containsTabIndex(int tabIndex) {
            return tabIndices.contains(tabIndex);
        }

        public int preferredTabIndex(Map<String, ResourceLocation> lastTabByGroup) {
            ResourceLocation rememberedId = lastTabByGroup.get(group.id());
            if (rememberedId != null) {
                CreativeModeTab remembered = RegistryCompat.getTab(rememberedId);
                if (remembered != null) {
                    int pos = creativeTabs.indexOf(remembered);
                    if (pos >= 0) {
                        return tabIndices.get(pos);
                    }
                }
            }
            CreativeModeTab managerPreferred = TabGroupManager.get().preferredTabForGroup(group);
            if (managerPreferred != null) {
                int pos = creativeTabs.indexOf(managerPreferred);
                if (pos >= 0) {
                    return tabIndices.get(pos);
                }
            }
            return tabIndices.get(0);
        }

        public @Nullable CreativeModeTab creativeTabForIndex(int tabIndex) {
            int pos = tabIndices.indexOf(tabIndex);
            return pos >= 0 ? creativeTabs.get(pos) : null;
        }
    }

    private final boolean blocks;
    private final List<Folder> folders;
    private final List<Integer> ungroupedTabIndices;
    private final int otherBlocksTabIndex;
    private final int inventoryTabIndex;
    private @Nullable Folder openFolder;

    private PickerTabGroups(boolean blocks, List<Folder> folders, List<Integer> ungroupedTabIndices,
                            int otherBlocksTabIndex, int inventoryTabIndex) {
        this.blocks = blocks;
        this.folders = folders;
        this.ungroupedTabIndices = ungroupedTabIndices;
        this.otherBlocksTabIndex = otherBlocksTabIndex;
        this.inventoryTabIndex = inventoryTabIndex;
    }

    public static @Nullable PickerTabGroups build(boolean blocks, Predicate<ItemStack> filter, int nativeTabCount) {
        if (nativeTabCount < 2) {
            return null;
        }

        Map<CreativeModeTab, Integer> tabIndexByCreative = new IdentityHashMap<>();
        int nextIndex = 1; // 0 is "All"
        for (CreativeModeTab creative : CreativeModeTabs.tabs()) {
            if (creative.getType() != CreativeModeTab.Type.CATEGORY || !creative.shouldDisplay()) {
                continue;
            }
            boolean hasMatchingItem = false;
            for (ItemStack stack : creative.getDisplayItems()) {
                if (filter.test(stack)) {
                    hasMatchingItem = true;
                    break;
                }
            }
            if (hasMatchingItem) {
                tabIndexByCreative.put(creative, nextIndex++);
            }
        }

        int otherBlocksIdx = blocks ? nextIndex++ : -1;
        int inventoryIdx = nextIndex++;

        if (nextIndex != nativeTabCount) {
            TabAssembler.LOGGER.warn("Tab count mismatch in ItemPickerScreen (expected {}, actual {}); using default tab bar",
                    nextIndex, nativeTabCount);
            return null;
        }

        TabGroupManager manager = TabGroupManager.get();
        manager.ensureLoaded();

        Set<CreativeModeTab> assigned = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Folder> folders = new ArrayList<>();
        for (TabGroup group : manager.groups()) {
            List<CreativeModeTab> groupCreatives = new ArrayList<>();
            List<Integer> groupIndices = new ArrayList<>();
            for (ResourceLocation tabId : group.tabs()) {
                CreativeModeTab creative = RegistryCompat.getTab(tabId);
                if (creative == null) {
                    continue;
                }
                Integer idx = tabIndexByCreative.get(creative);
                if (idx != null && assigned.add(creative)) {
                    groupCreatives.add(creative);
                    groupIndices.add(idx);
                }
            }
            if (!groupIndices.isEmpty()) {
                folders.add(new Folder(group, List.copyOf(groupCreatives), List.copyOf(groupIndices)));
            }
        }

        List<Integer> ungrouped = new ArrayList<>();
        for (CreativeModeTab creative : CreativeModeTabs.tabs()) {
            if (manager.isTabHidden(creative)) {
                continue;
            }
            Integer idx = tabIndexByCreative.get(creative);
            if (idx != null && assigned.add(creative)) {
                ungrouped.add(idx);
            }
        }

        return new PickerTabGroups(blocks, List.copyOf(folders), List.copyOf(ungrouped), otherBlocksIdx, inventoryIdx);
    }

    public void restoreOpenFolder(int currentTab) {
        if (currentTab == 0 || currentTab == otherBlocksTabIndex || currentTab == inventoryTabIndex) {
            openFolder = null;
            setLastOpenGroupId(null);
            return;
        }
        String lastId = lastOpenGroupId();
        if (lastId == null) {
            openFolder = null;
            return;
        }
        for (Folder folder : folders) {
            if (folder.group().id().equals(lastId)) {
                openFolder = folder;
                return;
            }
        }
        openFolder = null;
        setLastOpenGroupId(null);
    }

    public int visibleBarCount() {
        if (openFolder != null) {
            return 1 + openFolder.tabIndices().size();
        }
        int count = 1 + folders.size() + ungroupedTabIndices.size();
        if (otherBlocksTabIndex >= 0) {
            count++;
        }
        if (inventoryTabIndex >= 0) {
            count++;
        }
        return count;
    }

    public void rememberTab(int tabIndex) {
        if (tabIndex == 0 || tabIndex == otherBlocksTabIndex || tabIndex == inventoryTabIndex) {
            return;
        }
        for (Folder folder : folders) {
            CreativeModeTab creative = folder.creativeTabForIndex(tabIndex);
            if (creative != null) {
                ResourceLocation tabId = RegistryCompat.getTabId(creative);
                if (tabId != null) {
                    lastTabMap().put(folder.group().id(), tabId);
                }
                return;
            }
        }
    }

    public void renderBarSlot(ImDrawList drawList, ImGuiSprite slotSprite, int barIndex, float slot, float unit,
                              int currentTab, IntConsumer renderNativeTab, IntConsumer selectNativeTab,
                              Consumer<Runnable> deferAction) {
        if (openFolder != null) {
            if (barIndex == 0) {
                renderBackButton(drawList, slotSprite, openFolder, slot, unit, deferAction);
                return;
            }
            int childIdx = barIndex - 1;
            if (childIdx >= 0 && childIdx < openFolder.tabIndices().size()) {
                renderNativeTab.accept(openFolder.tabIndices().get(childIdx));
            }
            return;
        }

        if (barIndex == 0) {
            renderNativeTab.accept(0);
            return;
        }

        int cursor = 1;
        if (barIndex < cursor + folders.size()) {
            renderFolderButton(drawList, slotSprite, folders.get(barIndex - cursor), slot, unit, currentTab, selectNativeTab, deferAction);
            return;
        }
        cursor += folders.size();

        if (barIndex < cursor + ungroupedTabIndices.size()) {
            renderNativeTab.accept(ungroupedTabIndices.get(barIndex - cursor));
            return;
        }
        cursor += ungroupedTabIndices.size();

        if (otherBlocksTabIndex >= 0) {
            if (barIndex == cursor) {
                renderNativeTab.accept(otherBlocksTabIndex);
                return;
            }
            cursor++;
        }

        if (inventoryTabIndex >= 0 && barIndex == cursor) {
            renderNativeTab.accept(inventoryTabIndex);
        }
    }

    private void renderFolderButton(ImDrawList drawList, ImGuiSprite slotSprite, Folder folder, float slot, float unit,
                                    int currentTab, IntConsumer selectNativeTab, Consumer<Runnable> deferAction) {
        TabGroup group = folder.group();
        float x = ImGui.getCursorScreenPosX();
        float y = ImGui.getCursorScreenPosY();
        ImGui.pushID("tab_assembler_folder_" + group.id());
        boolean clicked = ImGui.invisibleButton("##folder", slot, slot);
        boolean hovered = ImGui.isItemHovered();

        ItemStack icon = group.iconStack();
        int safeColor = TabGroup.clampedTabColor(group.color());
        if (TabGroupManager.get().soberTabsEnabled()) {
            slotSprite.withColor(safeColor).draw(drawList, x, y, slot, slot);
            if (!icon.isEmpty()) {
                ImGuiItems.draw(drawList, icon, x + unit, y + unit, 16.0F * unit);
            }
        } else {
            ImGuiSprite.of(TabImGui.SPRITE_PICKER_GROUP_FOLDER)
                    .withColor(safeColor)
                    .draw(drawList, x, y, slot, slot);
            if (!icon.isEmpty()) {
                ImGuiItems.draw(drawList, icon, x + 3.0F * unit, y + 4.0F * unit, 12.0F * unit);
            }
        }

        boolean containsSelected = folder.containsTabIndex(currentTab);
        if (containsSelected) {
            drawSlotBorder(drawList, x, y, slot, unit, TabImGui.colorU32(SELECTED_BORDER));
        } else if (hovered) {
            drawSlotBorder(drawList, x, y, slot, unit, TabImGui.colorU32(HOVER_BORDER));
        }

        if (hovered) {
            int tabCount = folder.tabIndices().size();
            Component countLine = tabCount == 1
                    ? Component.translatable("tab_assembler.creative.tab_count_one")
                    : Component.translatable("tab_assembler.creative.tab_count", tabCount);
            ImGuiWidgets.tooltip(group.displayName(), countLine.copy().withStyle(ChatFormatting.GRAY));
        }

        if (clicked) {
            deferAction.accept(() -> {
                openFolder = folder;
                setLastOpenGroupId(group.id());
                if (!containsSelected) {
                    selectNativeTab.accept(folder.preferredTabIndex(lastTabMap()));
                }
            });
        }

        ImGui.popID();
    }

    private void renderBackButton(ImDrawList drawList, ImGuiSprite slotSprite, Folder folder, float slot, float unit,
                                  Consumer<Runnable> deferAction) {
        TabGroup group = folder.group();
        float x = ImGui.getCursorScreenPosX();
        float y = ImGui.getCursorScreenPosY();
        ImGui.pushID("tab_assembler_back");
        boolean clicked = ImGui.invisibleButton("##back", slot, slot);
        boolean hovered = ImGui.isItemHovered();

        int safeColor = TabGroup.clampedTabColor(group.color());
        if (TabGroupManager.get().soberTabsEnabled()) {
            slotSprite.withColor(safeColor).draw(drawList, x, y, slot, slot);
            ImGuiSprite.of(TabImGui.SPRITE_GROUP_BACK_ARROW)
                    .draw(drawList, x + unit, y + unit, 16.0F * unit, 16.0F * unit);
        } else {
            ImGuiSprite.of(TabImGui.SPRITE_PICKER_GROUP_FOLDER)
                    .withColor(safeColor)
                    .draw(drawList, x, y, slot, slot);
            ImGuiSprite.of(TabImGui.SPRITE_GROUP_BACK_ARROW)
                    .draw(drawList, x + unit, y + 2.0F * unit, 16.0F * unit, 16.0F * unit);
        }

        if (hovered) {
            drawSlotBorder(drawList, x, y, slot, unit, TabImGui.colorU32(HOVER_BORDER));
            ImGuiWidgets.tooltip(
                    Component.translatable("tab_assembler.creative.back"),
                    group.displayName().copy().withStyle(ChatFormatting.GRAY)
            );
        }

        if (clicked) {
            deferAction.accept(() -> {
                openFolder = null;
                setLastOpenGroupId(null);
            });
        }

        ImGui.popID();
    }

    private static void drawSlotBorder(ImDrawList drawList, float x, float y, float slot, float unit, int color) {
        drawList.addRectFilled(x - unit, y - unit, x + slot + unit, y, color);
        drawList.addRectFilled(x - unit, y + slot, x + slot + unit, y + slot + unit, color);
        drawList.addRectFilled(x - unit, y, x, y + slot, color);
        drawList.addRectFilled(x + slot, y, x + slot + unit, y + slot, color);
    }

    private @Nullable String lastOpenGroupId() {
        return blocks ? lastOpenBlockGroupId : lastOpenItemGroupId;
    }

    private void setLastOpenGroupId(@Nullable String groupId) {
        if (blocks) {
            lastOpenBlockGroupId = groupId;
        } else {
            lastOpenItemGroupId = groupId;
        }
    }

    private Map<String, ResourceLocation> lastTabMap() {
        return blocks ? LAST_BLOCK_TAB_PER_GROUP : LAST_ITEM_TAB_PER_GROUP;
    }
}
