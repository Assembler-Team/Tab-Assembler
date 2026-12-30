package net.to0pa.tab_assembler.client.ui;

import com.macuguita.assembler_core.client.api.picker.ItemPickerScreen;
import com.macuguita.assembler_core.client.api.render.ImGuiItems;
import com.macuguita.assembler_core.client.api.render.ImGuiSprite;
import com.macuguita.assembler_core.client.api.render.ImGuiText;
import com.macuguita.assembler_core.client.api.widget.ImGuiWidgets;
import com.macuguita.imgui.ImDrawList;
import com.macuguita.imgui.ImGui;
import com.macuguita.imgui.ImGuiListClipper;
import com.macuguita.imgui.callback.ImListClipperCallback;
import com.macuguita.imgui.flag.ImGuiCol;
import com.macuguita.imgui.flag.ImGuiKey;
import com.macuguita.imgui.flag.ImGuiMouseButton;
import com.macuguita.imgui.flag.ImGuiWindowFlags;
import com.macuguita.imgui.type.ImString;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.to0pa.tab_assembler.client.data.CustomTab;
import net.to0pa.tab_assembler.client.data.RegistryCompat;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

final class CustomTabsPanel {
    private static final ResourceLocation ITEM_SLOT_SPRITE =
            ResourceLocation.fromNamespaceAndPath("assembler_core", "item_slot");

    private static final float LEFT_COL_W = 92.0F;
    private static final float COL_GAP = 6.0F;
    private static final float SLOT_SIZE = 18.0F;
    private static final int PREVIEW_COLS = CustomTab.GRID_COLS;
    private static final float TILE_SIZE = 24.0F;
    private static final float TILE_GAP = 4.0F;
    private static final float LIST_PAD = 6.0F;
    private static final float LIST_TOP_PAD = 7.0F;
    private static final int LIST_TILES_PER_ROW = 3;

    private static final int SLOT_HOVER = 0x60FFFFFF;
    private static final int SLOT_DROP_TARGET = 0x55FFFFFF;
    private static final int CATEGORY_LINE_COLOR = 0x555555;
    private static final int CATEGORY_HOVER_BG = 0x1E000000;

    private record CatalogEntry(ResourceLocation id, ItemStack stack, String searchName, String searchId) {
    }

    private static final class PreviewRow {
        final boolean isCategory;
        final int categoryEntryIndex;
        final String categoryName;
        final boolean collapsed;
        final int[] slotEntryIndices;
        final int itemCount;
        final int rowStartEntryIndex;
        int rowEndEntryIndex;

        static PreviewRow category(int entryIndex, String name, boolean collapsed, int rowStart, int rowEnd) {
            return new PreviewRow(true, entryIndex, name, collapsed, new int[0], 0, rowStart, rowEnd);
        }

        static PreviewRow items(int[] slotEntryIndices, int itemCount, int rowStart, int rowEnd) {
            return new PreviewRow(false, -1, "", false, slotEntryIndices, itemCount, rowStart, rowEnd);
        }

        private PreviewRow(boolean isCategory, int categoryEntryIndex, String categoryName, boolean collapsed,
                           int[] slotEntryIndices, int itemCount, int rowStartEntryIndex, int rowEndEntryIndex) {
            this.isCategory = isCategory;
            this.categoryEntryIndex = categoryEntryIndex;
            this.categoryName = categoryName;
            this.collapsed = collapsed;
            this.slotEntryIndices = slotEntryIndices;
            this.itemCount = itemCount;
            this.rowStartEntryIndex = rowStartEntryIndex;
            this.rowEndEntryIndex = rowEndEntryIndex;
        }
    }

    private record PendingPreviewItemDrag(ResourceLocation tabId, int entryIndex, ItemStack stack,
                                          float pressX, float pressY) {
    }

    private record PendingCatalogItemDrag(ResourceLocation tabId, ResourceLocation itemId, ItemStack stack,
                                          float pressX, float pressY) {
    }

    private record PendingCategoryDrag(ResourceLocation tabId, int existingEntryIndex, String label,
                                       float pressX, float pressY) {
        boolean isNew() {
            return existingEntryIndex < 0;
        }
    }

    private final List<CustomTab> workingCustomTabs;
    private final ImString nameField = new ImString(64);
    private final ImString itemSearch = new ImString(64);
    private final ImString renameCategoryField = new ImString(48);
    private final List<CatalogEntry> allCatalog = new ArrayList<>();
    private List<CatalogEntry> filteredCatalog = List.of();
    private boolean catalogLoaded;
    private @Nullable ResourceLocation selectedTabId;
    private @Nullable ResourceLocation syncedNameTabId;

    // Collapsed category indices per custom tab inside the editor preview
    private final Map<ResourceLocation, Set<Integer>> editorCollapsed = new HashMap<>();

    // Inline category rename state
    private @Nullable ResourceLocation renamingTabId;
    private int renamingEntryIndex = -1;
    private boolean focusRenameField;

    // Preview item drag state
    private @Nullable PendingPreviewItemDrag pendingPreviewItemPress;
    private @Nullable ResourceLocation draggingPreviewTabId;
    private int draggingPreviewEntryIndex = -1;
    private ItemStack draggingPreviewStack = ItemStack.EMPTY;
    private @Nullable List<CustomTab.Entry> previewDragBackup;
    private @Nullable Set<Integer> previewCollapsedBackup;

    // Catalog item drag state
    private @Nullable PendingCatalogItemDrag pendingCatalogItemPress;
    private @Nullable PendingCatalogItemDrag draggingCatalogItem;
    private int catalogDropEntryIndex = -1;
    private int catalogDropRow = -1;
    private int catalogDropCol = -1;

    // Category divider drag state (new from right panel, or reordering existing category row)
    private @Nullable PendingCategoryDrag pendingCategoryPress;
    private @Nullable PendingCategoryDrag draggingCategory;
    private int categoryDropEntryIndex = -1;
    private int categoryDropRow = -1;
    private boolean categoryDropAbove = true;

    CustomTabsPanel(List<CustomTab> workingCustomTabs) {
        this.workingCustomTabs = workingCustomTabs;
        if (!workingCustomTabs.isEmpty()) {
            selectTab(workingCustomTabs.get(0));
        }
    }

    boolean isDragging() {
        return draggingPreviewEntryIndex >= 0 || draggingCatalogItem != null || draggingCategory != null;
    }

    boolean isInteracting() {
        return isDragging() || renamingEntryIndex >= 0;
    }

    void cancelInteraction() {
        if (renamingEntryIndex >= 0) {
            renamingEntryIndex = -1;
            renamingTabId = null;
            focusRenameField = false;
        }
        cancelDrag();
    }

    void cancelDrag() {
        if (draggingPreviewEntryIndex >= 0 && previewDragBackup != null && draggingPreviewTabId != null) {
            for (CustomTab customTab : workingCustomTabs) {
                if (customTab.id().equals(draggingPreviewTabId)) {
                    customTab.entries().clear();
                    customTab.entries().addAll(previewDragBackup);
                    break;
                }
            }
            if (previewCollapsedBackup != null) {
                editorCollapsed.put(draggingPreviewTabId, new HashSet<>(previewCollapsedBackup));
            }
        }
        pendingPreviewItemPress = null;
        draggingPreviewTabId = null;
        draggingPreviewEntryIndex = -1;
        draggingPreviewStack = ItemStack.EMPTY;
        previewDragBackup = null;
        previewCollapsedBackup = null;

        pendingCatalogItemPress = null;
        draggingCatalogItem = null;
        catalogDropEntryIndex = -1;
        catalogDropRow = -1;
        catalogDropCol = -1;

        pendingCategoryPress = null;
        draggingCategory = null;
        categoryDropEntryIndex = -1;
        categoryDropRow = -1;
    }

    void selectTab(CustomTab tab) {
        cancelInteraction();
        selectedTabId = tab.id();
        syncedNameTabId = tab.id();
        nameField.set(tab.name());
    }

    void clearSelection() {
        cancelInteraction();
        selectedTabId = null;
        syncedNameTabId = null;
        nameField.set("");
    }

    private Optional<CustomTab> selectedTab() {
        if (selectedTabId == null) {
            return Optional.empty();
        }
        for (CustomTab customTab : workingCustomTabs) {
            if (customTab.id().equals(selectedTabId)) {
                return Optional.of(customTab);
            }
        }
        if (!workingCustomTabs.isEmpty()) {
            CustomTab first = workingCustomTabs.get(0);
            selectTab(first);
            return Optional.of(first);
        }
        selectedTabId = null;
        syncedNameTabId = null;
        return Optional.empty();
    }

    private Set<Integer> collapsedSet(ResourceLocation tabId) {
        return editorCollapsed.computeIfAbsent(tabId, key -> new HashSet<>());
    }

    void render(Screen hostScreen, float innerW, float bodyH, float unit, RenderPass pass,
                Consumer<Runnable> deferAction, Consumer<ResourceLocation> onDeleteCustomTab) {
        ensureCatalogLoaded();

        float leftX = ImGui.getCursorScreenPosX();
        float startY = ImGui.getCursorScreenPosY();
        ImDrawList drawList = ImGui.getWindowDrawList();

        // Bold page sub-title: "Edit Custom Tabs"
        ImGuiText subTitle = ImGuiText.of(Component.translatable("tab_assembler.editor.custom_tabs.title")
                        .withStyle(ChatFormatting.BOLD))
                .withColor(TabImGui.DARK_TEXT);
        subTitle.draw(drawList, leftX, startY);

        float colsY = startY + subTitle.height() + 5.0F * unit;
        float colsH = Math.max(60.0F * unit, bodyH - (colsY - startY));

        float minColGap = COL_GAP * unit;
        float slot = SLOT_SIZE * unit;
        float scrollRoom = 6.0F * unit;

        float leftW = LEFT_COL_W * unit;
        float midW = PREVIEW_COLS * slot + scrollRoom;
        float availRightW = innerW - leftW - midW - minColGap * 2.0F;
        int catalogCols = Math.max(3, (int) Math.floor((availRightW - scrollRoom) / slot));
        float rightW = catalogCols * slot + scrollRoom;
        float colGap = (float) Math.floor(Math.max(minColGap, (innerW - leftW - midW - rightW) * 0.5F) / unit) * unit;

        float midX = leftX + leftW + colGap;
        float rightX = Math.max(midX + midW + minColGap, leftX + innerW - rightW);

        int childFlags = pass.isBackdrop()
                ? (ImGuiWindowFlags.NoInputs | ImGuiWindowFlags.NoScrollWithMouse)
                : ImGuiWindowFlags.None;

        float labelH = 10.0F * unit;
        float fieldH = 16.0F * unit;
        float topControlsH = labelH + fieldH + 4.0F * unit;
        float gridY = colsY + topControlsH;
        float gridH = Math.max(slot * 3.0F, colsY + colsH - gridY);

        CustomTab selected = selectedTab().orElse(null);
        if (selected != null && !selected.id().equals(syncedNameTabId)) {
            syncedNameTabId = selected.id();
            nameField.set(selected.name());
        }

        catalogDropEntryIndex = -1;
        catalogDropRow = -1;
        catalogDropCol = -1;
        categoryDropEntryIndex = -1;
        categoryDropRow = -1;

        // --- Column 1 (Left): Custom Tabs list ---
        renderCustomTabsList(drawList, leftX, colsY, leftW, colsH, labelH, unit, childFlags, pass, selected);

        // --- Column 2 (Middle): Icon + Tab name + Delete + 9-column tab preview ---
        renderPreviewColumn(hostScreen, drawList, midX, colsY, midW, labelH, fieldH, gridY, gridH, slot, unit,
                childFlags, pass, selected, deferAction, onDeleteCustomTab);

        // --- Column 3 (Right): Items search + draggable category divider + flat item grid ---
        renderCatalogColumn(drawList, rightX, colsY, rightW, catalogCols, labelH, gridY, gridH, slot, unit,
                childFlags, pass, selected);

        handleDragUpdates(selected, unit, pass);
    }

    private void renderCustomTabsList(ImDrawList drawList, float x, float y, float width, float totalH,
                                      float labelH, float unit, int childFlags, RenderPass pass,
                                      @Nullable CustomTab selected) {
        ImGuiText.of(Component.translatable("tab_assembler.editor.custom_tabs.list_label"))
                .withColor(TabImGui.DARK_TEXT)
                .draw(drawList, x, y);

        float boxY = y + labelH + 2.0F * unit;
        float boxH = Math.max(40.0F * unit, y + totalH - boxY);
        ImGuiSprite.of(TabImGui.SPRITE_TAB_FRAME).draw(drawList, x, boxY, width, boxH);

        float pad = LIST_PAD * unit;
        float topPad = LIST_TOP_PAD * unit;
        float tileSize = TILE_SIZE * unit;
        float tileGap = TILE_GAP * unit;

        ImGui.setCursorScreenPos(x, boxY);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0);
        if (ImGuiWidgets.beginChild("##custom_tabs_list", width, boxH, childFlags)) {
            ImDrawList listDraw = ImGui.getWindowDrawList();
            float originX = ImGui.getCursorScreenPosX();
            float originY = ImGui.getCursorScreenPosY();

            if (workingCustomTabs.isEmpty()) {
                ImGuiText empty = ImGuiText.of(Component.translatable("tab_assembler.editor.custom_tabs.empty_list"))
                        .withColor(TabImGui.MUTED_TEXT);
                empty.draw(listDraw, originX + (width - empty.width()) * 0.5F,
                        originY + (boxH - empty.height()) * 0.5F);
            } else {
                for (int i = 0; i < workingCustomTabs.size(); i++) {
                    CustomTab ct = workingCustomTabs.get(i);
                    int col = i % LIST_TILES_PER_ROW;
                    int row = i / LIST_TILES_PER_ROW;
                    float tx = originX + pad + col * (tileSize + tileGap);
                    float ty = originY + topPad + row * (tileSize + tileGap);

                    ImGui.setCursorScreenPos(tx, ty);
                    ImGui.pushID("custom_tab_tile_" + ct.id());
                    boolean clicked = ImGui.invisibleButton("##ct_tile", tileSize, tileSize);
                    boolean hovered = pass.isInteractive() && !isDragging() && ImGui.isItemHovered();
                    boolean isSelected = selected != null && selected.id().equals(ct.id());

                    ResourceLocation tileSprite = isSelected
                            ? TabImGui.SPRITE_CUSTOM_TAB_TILE_SELECTED
                            : (hovered ? TabImGui.SPRITE_CUSTOM_TAB_TILE_HOVERED : TabImGui.SPRITE_CUSTOM_TAB_TILE);
                    ImGuiSprite.of(tileSprite).draw(listDraw, tx, ty, tileSize, tileSize);
                    ImGuiItems.draw(listDraw, ct.iconStack(), tx + 4.0F * unit, ty + 4.0F * unit, 16.0F * unit);

                    if (hovered) {
                        int count = ct.itemCount();
                        Component countLine = count == 1
                                ? Component.translatable("tab_assembler.editor.custom_tabs.item_count_one")
                                : Component.translatable("tab_assembler.editor.custom_tabs.item_count", count);
                        ImGuiWidgets.tooltip(ct.displayName(), countLine.copy().withStyle(ChatFormatting.GRAY));
                    }

                    if (clicked && pass.isInteractive() && !isDragging()) {
                        selectTab(ct);
                    }
                    ImGui.popID();
                }

                int rows = (workingCustomTabs.size() + LIST_TILES_PER_ROW - 1) / LIST_TILES_PER_ROW;
                float contentBottom = topPad + pad + rows * tileSize + Math.max(0, rows - 1) * tileGap;
                ImGui.setCursorScreenPos(originX, originY + contentBottom);
                ImGui.dummy(width - 4.0F * unit, unit);
            }
        }
        ImGuiWidgets.endChild();
        ImGui.popStyleColor();
    }

    private void renderPreviewColumn(Screen hostScreen, ImDrawList drawList, float x, float y, float width,
                                     float labelH, float fieldH, float gridY, float gridH, float slot, float unit,
                                     int childFlags, RenderPass pass, @Nullable CustomTab selected,
                                     Consumer<Runnable> deferAction, Consumer<ResourceLocation> onDeleteCustomTab) {
        if (selected == null) {
            ImGuiText prompt = ImGuiText.of(Component.translatable("tab_assembler.editor.custom_tabs.select_prompt"))
                    .withColor(0x555555);
            prompt.draw(drawList, x + Math.max(0.0F, (width - prompt.width()) * 0.5F),
                    gridY + Math.max(0.0F, (gridH - prompt.height()) * 0.5F));
            return;
        }

        // Icon slot button on the left of the header
        float iconY = y + labelH + fieldH - slot;
        ImGui.setCursorScreenPos(x, iconY);
        ItemStack iconStack = selected.iconStack();
        if (ImGuiWidgets.itemSlot("##custom_tab_icon", iconStack) && pass.isInteractive()) {
            deferAction.accept(() -> {
                Minecraft mc = Minecraft.getInstance();
                mc.setScreen(ItemPickerScreen.items(hostScreen, pick -> {
                    if (!pick.stack().isEmpty()) {
                        selected.setIconItem(RegistryCompat.getItemId(pick.stack().getItem()));
                    }
                }));
            });
        }
        if (pass.isInteractive() && !isDragging() && ImGui.isItemHovered()) {
            ImGuiWidgets.tooltip(
                    Component.translatable("tab_assembler.editor.custom_tabs.pick_icon"),
                    iconStack.getHoverName().copy().withStyle(ChatFormatting.GRAY)
            );
        }

        // "Tab name" label + input field + delete button
        float nameX = x + slot + 4.0F * unit;
        float delSize = 16.0F * unit;
        float fieldW = Math.max(40.0F * unit, width - (nameX - x) - delSize - 3.0F * unit);
        ImGuiText.of(Component.translatable("tab_assembler.editor.custom_tabs.tab_name"))
                .withColor(TabImGui.DARK_TEXT)
                .draw(drawList, nameX, y);

        ImGui.setCursorScreenPos(nameX, y + labelH);
        ImGui.setNextItemWidth(fieldW);
        if (ImGuiWidgets.textField("##custom_tab_name",
                Component.translatable("tab_assembler.editor.custom_tabs.tab_name_hint").getString(),
                nameField) && pass.isInteractive()) {
            selected.setName(nameField.get());
        }

        ImGui.setCursorScreenPos(nameX + fieldW + 3.0F * unit, y + labelH);
        if (ImGuiWidgets.iconButton(TabImGui.ICON_TRASH,
                Component.translatable("tab_assembler.editor.custom_tabs.delete")) && pass.isInteractive()) {
            ResourceLocation toRemove = selected.id();
            deferAction.accept(() -> onDeleteCustomTab.accept(toRemove));
        }

        // 9-column creative tab item & category preview grid
        ImGuiSprite slotSprite = ImGuiSprite.of(ITEM_SLOT_SPRITE);
        List<CustomTab.Entry> entries = selected.entries();
        Set<Integer> collapsed = collapsedSet(selected.id());
        collapsed.removeIf(idx -> idx < 0 || idx >= entries.size() || !entries.get(idx).isCategory());
        int minVisibleRows = Math.max(5, (int) Math.ceil(gridH / slot));

        ImGui.setCursorScreenPos(x, gridY);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0);
        if (ImGuiWidgets.beginChild("##custom_tab_preview", width, gridH, childFlags)) {
            ImDrawList gridDraw = ImGui.getWindowDrawList();
            float contentOriginX = ImGui.getCursorScreenPosX();
            float contentOriginY = ImGui.getCursorScreenPosY();
            float mx = ImGui.getMousePosX();
            float my = ImGui.getMousePosY();
            float gridPixelW = PREVIEW_COLS * slot;

            boolean mouseInPreview = pass.isInteractive()
                    && mx >= x && mx <= x + width
                    && my >= gridY && my <= gridY + gridH;

            // Gentle edge auto-scroll while dragging near top or bottom of preview grid
            if (mouseInPreview && isDragging()) {
                float dt = Math.min(0.05F, Math.max(0.0F, ImGui.getIO().getDeltaTime()));
                float edgeBand = slot * 0.75F;
                float scrollSpeed = 160.0F * unit * dt;
                if (my < gridY + edgeBand) {
                    ImGui.setScrollY(Math.max(0.0F, ImGui.getScrollY() - scrollSpeed));
                } else if (my > gridY + gridH - edgeBand) {
                    ImGui.setScrollY(Math.min(ImGui.getScrollMaxY(), ImGui.getScrollY() + scrollSpeed));
                }
                contentOriginY = gridY - ImGui.getScrollY();
            }

            List<PreviewRow> rows = buildPreviewRows(entries, collapsed, minVisibleRows);

            // Live-reflow while dragging an existing item inside the preview grid
            if (mouseInPreview && draggingPreviewEntryIndex >= 0
                    && selected.id().equals(draggingPreviewTabId)
                    && draggingPreviewEntryIndex < entries.size()
                    && !rows.isEmpty()) {
                int rIdx = cellAt(my - contentOriginY, slot, rows.size());
                int col = cellAt(mx - contentOriginX, slot, PREVIEW_COLS);
                PreviewRow hoverRow = rows.get(rIdx);
                int targetEntryIdx;
                if (hoverRow.isCategory) {
                    float relInRow = (my - contentOriginY) - rIdx * slot;
                    targetEntryIdx = relInRow < slot * 0.5F ? hoverRow.rowStartEntryIndex : hoverRow.rowEndEntryIndex;
                } else if (col < hoverRow.itemCount) {
                    targetEntryIdx = hoverRow.slotEntryIndices[col];
                } else {
                    targetEntryIdx = hoverRow.rowEndEntryIndex;
                }
                int finalIdx = targetEntryIdx > draggingPreviewEntryIndex ? targetEntryIdx - 1 : targetEntryIdx;
                finalIdx = Math.max(0, Math.min(entries.size() - 1, finalIdx));
                if (finalIdx != draggingPreviewEntryIndex) {
                    moveEntry(entries, collapsed, draggingPreviewEntryIndex, finalIdx);
                    draggingPreviewEntryIndex = finalIdx;
                    rows = buildPreviewRows(entries, collapsed, minVisibleRows);
                }
            }

            // Compute target drop slot while dragging a catalog item
            if (mouseInPreview && draggingCatalogItem != null
                    && selected.id().equals(draggingCatalogItem.tabId())
                    && !rows.isEmpty()) {
                int rIdx = cellAt(my - contentOriginY, slot, rows.size());
                int col = cellAt(mx - contentOriginX, slot, PREVIEW_COLS);
                PreviewRow hoverRow = rows.get(rIdx);
                catalogDropRow = rIdx;
                if (hoverRow.isCategory) {
                    float relInRow = (my - contentOriginY) - rIdx * slot;
                    catalogDropEntryIndex = relInRow < slot * 0.5F ? hoverRow.rowStartEntryIndex : hoverRow.rowEndEntryIndex;
                    catalogDropCol = -1;
                } else if (col < hoverRow.itemCount) {
                    catalogDropEntryIndex = hoverRow.slotEntryIndices[col];
                    catalogDropCol = col;
                } else {
                    catalogDropEntryIndex = hoverRow.rowEndEntryIndex;
                    catalogDropCol = hoverRow.itemCount;
                }
            }

            // Compute target drop row while dragging a full-length category divider
            if (mouseInPreview && draggingCategory != null
                    && selected.id().equals(draggingCategory.tabId())
                    && !rows.isEmpty()) {
                int rIdx = cellAt(my - contentOriginY, slot, rows.size());
                float relInRow = (my - contentOriginY) - rIdx * slot;
                PreviewRow hoverRow = rows.get(rIdx);
                categoryDropRow = rIdx;
                categoryDropAbove = relInRow < slot * 0.5F;
                categoryDropEntryIndex = categoryDropAbove ? hoverRow.rowStartEntryIndex : hoverRow.rowEndEntryIndex;
            }

            final List<PreviewRow> finalRows = rows;
            final boolean dragging = isDragging();
            final int activeCatDropRow = categoryDropRow;
            final boolean activeCatDropAbove = categoryDropAbove;
            final int activeItemDropRow = catalogDropRow;
            final int activeItemDropCol = catalogDropCol;

            ImGuiListClipper.forEach(finalRows.size(), Math.round(slot), new ImListClipperCallback() {
                @Override
                public void accept(int rowIdx) {
                    float rowX = ImGui.getCursorScreenPosX();
                    float rowY = ImGui.getCursorScreenPosY();
                    ImGui.dummy(gridPixelW, slot);

                    PreviewRow pRow = finalRows.get(rowIdx);
                    if (pRow.isCategory) {
                        renderPreviewCategoryRow(gridDraw, selected, pRow, rowX, rowY, gridPixelW, slot, unit,
                                pass, collapsed, deferAction);
                    } else {
                        for (int col = 0; col < PREVIEW_COLS; col++) {
                            float sx = rowX + col * slot;
                            slotSprite.draw(gridDraw, sx, rowY, slot, slot);

                            int entryIdx = col < pRow.itemCount ? pRow.slotEntryIndices[col] : -1;

                            if (activeItemDropRow == rowIdx && activeItemDropCol == col) {
                                gridDraw.addRectFilled(sx + unit, rowY + unit, sx + slot - unit, rowY + slot - unit,
                                        TabImGui.colorU32(SLOT_DROP_TARGET));
                                gridDraw.addRectFilled(sx, rowY + unit, sx + 2.0F * unit, rowY + slot - unit,
                                        TabImGui.colorU32(TabImGui.ACCENT_RED_LIGHT, 1.0F));
                            }

                            if (entryIdx < 0 || entryIdx >= entries.size()) {
                                continue;
                            }

                            if (draggingPreviewEntryIndex == entryIdx && selected.id().equals(draggingPreviewTabId)) {
                                gridDraw.addRectFilled(sx + unit, rowY + unit, sx + slot - unit, rowY + slot - unit,
                                        TabImGui.colorU32(SLOT_DROP_TARGET));
                                continue;
                            }

                            CustomTab.Entry entry = entries.get(entryIdx);
                            if (entry.itemId() == null) {
                                continue;
                            }
                            ItemStack stack = RegistryCompat.resolveItemStack(entry.itemId());
                            ImGui.setCursorScreenPos(sx, rowY);
                            ImGui.pushID("prev_item_" + entryIdx);
                            ImGui.invisibleButton("##preview_item", slot, slot);
                            boolean hovered = pass.isInteractive() && !dragging && ImGui.isItemHovered();
                            ImGuiItems.draw(gridDraw, stack, sx + unit, rowY + unit, 16.0F * unit);

                            if (hovered) {
                                gridDraw.addRectFilled(sx + unit, rowY + unit, sx + slot - unit, rowY + slot - unit,
                                        TabImGui.colorU32(SLOT_HOVER));
                                ImGuiWidgets.tooltip(
                                        stack.getHoverName(),
                                        Component.translatable("tab_assembler.editor.custom_tabs.click_remove")
                                                .withStyle(ChatFormatting.GRAY)
                                );

                                if (ImGui.isMouseClicked(ImGuiMouseButton.Left)) {
                                    renamingEntryIndex = -1;
                                    pendingPreviewItemPress = new PendingPreviewItemDrag(
                                            selected.id(), entryIdx, stack.copy(),
                                            ImGui.getMousePosX(), ImGui.getMousePosY());
                                } else if (ImGui.isMouseClicked(ImGuiMouseButton.Right)) {
                                    deferAction.accept(() -> removeEntry(selected.entries(), collapsed, entryIdx));
                                }
                            }
                            ImGui.popID();
                        }
                    }

                    // Draw full-width horizontal drop indicator line when dragging a category divider
                    if (activeCatDropRow == rowIdx) {
                        float lineY = activeCatDropAbove ? rowY : (rowY + slot - 2.0F * unit);
                        gridDraw.addRectFilled(rowX, lineY, rowX + gridPixelW, lineY + 2.0F * unit,
                                TabImGui.colorU32(TabImGui.ACCENT_RED_LIGHT, 1.0F));
                    }

                    ImGui.setCursorScreenPos(rowX, rowY + slot);
                }
            });
        }
        ImGuiWidgets.endChild();
        ImGui.popStyleColor();
    }

    private void renderPreviewCategoryRow(ImDrawList gridDraw, CustomTab selected, PreviewRow pRow,
                                          float rowX, float rowY, float rowW, float slot, float unit,
                                          RenderPass pass, Set<Integer> collapsed,
                                          Consumer<Runnable> deferAction) {
        int entryIdx = pRow.categoryEntryIndex;
        boolean dragging = isDragging();
        boolean isBeingDragged = draggingCategory != null
                && !draggingCategory.isNew()
                && draggingCategory.existingEntryIndex() == entryIdx
                && selected.id().equals(draggingCategory.tabId());
        boolean isRenaming = renamingEntryIndex == entryIdx && selected.id().equals(renamingTabId);

        if (isBeingDragged) {
            gridDraw.addRectFilled(rowX, rowY + unit, rowX + rowW, rowY + slot - unit,
                    TabImGui.colorU32(SLOT_DROP_TARGET));
            return;
        }

        boolean rowHovered = pass.isInteractive() && !dragging
                && ImGui.isMouseHoveringRect(rowX, rowY, rowX + rowW, rowY + slot);

        if (rowHovered && !isRenaming) {
            gridDraw.addRectFilled(rowX, rowY + unit, rowX + rowW, rowY + slot - unit,
                    TabImGui.colorU32(CATEGORY_HOVER_BG));
        }

        // 1. Clickable chevron button (toggle collapse/expand)
        float chevronZoneW = 11.0F * unit;
        ImGui.pushID("prev_cat_" + entryIdx);
        ImGui.setCursorScreenPos(rowX, rowY);
        boolean chevronClicked = ImGui.invisibleButton("##cat_toggle", chevronZoneW, slot);
        boolean chevronHovered = pass.isInteractive() && !dragging && ImGui.isItemHovered();
        int chevronColor = TabImGui.colorU32(chevronHovered ? 0x151515 : TabImGui.DARK_TEXT, 1.0F);
        if (pRow.collapsed) {
            drawCollapsedChevron(gridDraw, rowX + 3.0F * unit, rowY + 7.0F * unit, unit, chevronColor);
        } else {
            drawExpandedChevron(gridDraw, rowX + 3.0F * unit, rowY + 7.0F * unit, unit, chevronColor);
        }
        if (chevronClicked && pass.isInteractive() && !dragging) {
            if (!collapsed.add(entryIdx)) {
                collapsed.remove(entryIdx);
            }
        }

        float nameX = rowX + 12.0F * unit;
        float removeBtnW = 12.0F * unit;
        float removeBtnX = rowX + rowW - removeBtnW;

        if (isRenaming) {
            float renameW = Math.max(40.0F * unit, removeBtnX - nameX - 4.0F * unit);
            ImGui.setCursorScreenPos(nameX, rowY + unit);
            ImGui.setNextItemWidth(renameW);
            if (focusRenameField) {
                ImGui.setKeyboardFocusHere();
                focusRenameField = false;
            }
            if (ImGuiWidgets.textField("##cat_rename_input", CustomTab.DEFAULT_CATEGORY_NAME, renameCategoryField)
                    && pass.isInteractive() && entryIdx >= 0 && entryIdx < selected.entries().size()) {
                selected.entries().set(entryIdx, CustomTab.Entry.category(renameCategoryField.get()));
            }
            boolean enterPressed = ImGui.isKeyPressed(ImGuiKey.Enter) || ImGui.isKeyPressed(ImGuiKey.KeypadEnter);
            boolean clickedOutside = !ImGui.isItemHovered() && ImGui.isMouseClicked(ImGuiMouseButton.Left);
            if (enterPressed || clickedOutside) {
                renamingEntryIndex = -1;
                renamingTabId = null;
            }
        } else {
            // 2. Delete 'x' hitbox on far right when hovered
            boolean removeHovered = false;
            boolean removeClicked = false;
            if (rowHovered) {
                ImGui.setCursorScreenPos(removeBtnX, rowY);
                removeClicked = ImGui.invisibleButton("##cat_del", removeBtnW, slot);
                removeHovered = pass.isInteractive() && ImGui.isItemHovered();
            }

            // 3. Main bar hitbox (click to rename, drag to move, right-click to delete)
            float barRight = rowHovered ? removeBtnX : (rowX + rowW);
            ImGui.setCursorScreenPos(nameX, rowY);
            ImGui.invisibleButton("##cat_bar_hit", Math.max(4.0F * unit, barRight - nameX), slot);
            boolean barHovered = pass.isInteractive() && !dragging && ImGui.isItemHovered();

            ImGuiText labelText = ImGuiText.of(Component.literal(pRow.categoryName).withStyle(ChatFormatting.BOLD))
                    .withColor(TabImGui.DARK_TEXT);
            float labelY = rowY + (slot - labelText.height()) * 0.5F;
            labelText.draw(gridDraw, nameX, labelY);

            float lineStartX = nameX + labelText.width() + 4.0F * unit;
            float lineEndX = rowHovered ? (removeBtnX - 2.0F * unit) : (rowX + rowW - 2.0F * unit);
            float lineY = rowY + slot * 0.5F;
            if (lineStartX < lineEndX) {
                gridDraw.addRectFilled(lineStartX, lineY, lineEndX, lineY + unit,
                        TabImGui.colorU32(CATEGORY_LINE_COLOR, 1.0F));
            }

            if (rowHovered) {
                ImGuiText xText = ImGuiText.of(Component.literal("x"))
                        .withColor(removeHovered ? TabImGui.ACCENT_RED : 0x666666);
                xText.draw(gridDraw,
                        removeBtnX + (removeBtnW - xText.width()) * 0.5F,
                        rowY + (slot - xText.height()) * 0.5F);
                if (removeHovered) {
                    ImGuiWidgets.tooltip(Component.translatable("tab_assembler.editor.custom_tabs.delete_category"));
                }
            }

            if (removeClicked && pass.isInteractive()) {
                deferAction.accept(() -> removeEntry(selected.entries(), collapsed, entryIdx));
            } else if (barHovered) {
                ImGuiWidgets.tooltip(
                        Component.literal(pRow.categoryName).withStyle(ChatFormatting.BOLD),
                        Component.translatable("tab_assembler.editor.custom_tabs.category_hint")
                                .withStyle(ChatFormatting.GRAY)
                );
                if (ImGui.isMouseClicked(ImGuiMouseButton.Left)) {
                    pendingCategoryPress = new PendingCategoryDrag(
                            selected.id(), entryIdx, pRow.categoryName,
                            ImGui.getMousePosX(), ImGui.getMousePosY());
                } else if (ImGui.isMouseClicked(ImGuiMouseButton.Right)) {
                    deferAction.accept(() -> removeEntry(selected.entries(), collapsed, entryIdx));
                }
            }
        }
        ImGui.popID();
    }

    private void renderCatalogColumn(ImDrawList drawList, float x, float y, float width, int catalogCols,
                                     float labelH, float gridY, float gridH, float slot, float unit,
                                     int childFlags, RenderPass pass, @Nullable CustomTab selected) {
        float catalogGridW = catalogCols * slot;

        ImGuiText.of(Component.translatable("tab_assembler.editor.custom_tabs.items_label"))
                .withColor(TabImGui.DARK_TEXT)
                .draw(drawList, x, y);

        ImGui.setCursorScreenPos(x, y + labelH);
        ImGui.setNextItemWidth(width);
        if (ImGuiWidgets.textField("##custom_tab_item_search",
                Component.translatable("tab_assembler.editor.custom_tabs.search_hint").getString(),
                itemSearch) && pass.isInteractive()) {
            refreshCatalogFilter();
        }

        // Draggable full-length category divider widget directly above the item grid
        float catBarGap = 4.0F * unit;
        float catBarW = catalogGridW;
        ImGui.setCursorScreenPos(x, gridY);
        ImGui.invisibleButton("##add_category_drag", catBarW, slot);
        boolean catHovered = pass.isInteractive() && !isDragging() && ImGui.isItemHovered();

        ResourceLocation catBg = catHovered ? TabImGui.SPRITE_TAB_TILE_HOVERED : TabImGui.SPRITE_TAB_TILE;
        ImGuiSprite.of(catBg).draw(drawList, x, gridY, catBarW, slot);
        drawExpandedChevron(drawList, x + 5.0F * unit, gridY + 7.0F * unit, unit,
                TabImGui.colorU32(TabImGui.DARK_TEXT, 1.0F));
        ImGuiText catLabel = ImGuiText.of(Component.translatable("tab_assembler.editor.custom_tabs.category_item")
                        .withStyle(ChatFormatting.BOLD))
                .withColor(TabImGui.DARK_TEXT);
        float catLabelX = x + 13.0F * unit;
        catLabel.draw(drawList, catLabelX, gridY + (slot - catLabel.height()) * 0.5F);
        float catLineStart = catLabelX + catLabel.width() + 4.0F * unit;
        float catLineEnd = x + catBarW - 5.0F * unit;
        if (catLineStart < catLineEnd) {
            drawList.addRectFilled(catLineStart, gridY + slot * 0.5F, catLineEnd, gridY + slot * 0.5F + unit,
                    TabImGui.colorU32(CATEGORY_LINE_COLOR, 1.0F));
        }

        if (catHovered && selected != null) {
            ImGuiWidgets.tooltip(
                    Component.translatable("tab_assembler.editor.custom_tabs.category_item"),
                    Component.translatable("tab_assembler.editor.custom_tabs.drag_category_divider")
                            .withStyle(ChatFormatting.GRAY)
            );
            if (ImGui.isMouseClicked(ImGuiMouseButton.Left)) {
                renamingEntryIndex = -1;
                pendingCategoryPress = new PendingCategoryDrag(
                        selected.id(), -1, CustomTab.DEFAULT_CATEGORY_NAME,
                        ImGui.getMousePosX(), ImGui.getMousePosY());
            }
        }

        // Flat searchable item catalog
        float itemsGridY = gridY + slot + catBarGap;
        float itemsGridH = Math.max(slot * 2.0F, gridH - slot - catBarGap);
        int minVisibleRows = Math.max(4, (int) Math.ceil(itemsGridH / slot));
        int rows = Math.max(minVisibleRows, (filteredCatalog.size() + catalogCols - 1) / catalogCols);
        ImGuiSprite slotSprite = ImGuiSprite.of(ITEM_SLOT_SPRITE);
        final boolean dragging = isDragging();

        ImGui.setCursorScreenPos(x, itemsGridY);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0);
        if (ImGuiWidgets.beginChild("##custom_tab_catalog", width, itemsGridH, childFlags)) {
            ImDrawList catDraw = ImGui.getWindowDrawList();
            ImGuiListClipper.forEach(rows, Math.round(slot), new ImListClipperCallback() {
                @Override
                public void accept(int row) {
                    float rowX = ImGui.getCursorScreenPosX();
                    float rowY = ImGui.getCursorScreenPosY();
                    ImGui.dummy(catalogGridW, slot);

                    for (int col = 0; col < catalogCols; col++) {
                        int index = row * catalogCols + col;
                        float sx = rowX + col * slot;
                        slotSprite.draw(catDraw, sx, rowY, slot, slot);

                        if (index >= filteredCatalog.size()) {
                            continue;
                        }

                        CatalogEntry entry = filteredCatalog.get(index);
                        ImGui.setCursorScreenPos(sx, rowY);
                        ImGui.pushID(index);
                        ImGui.invisibleButton("##cat_item", slot, slot);
                        boolean hovered = pass.isInteractive() && !dragging && ImGui.isItemHovered();

                        ImGuiItems.draw(catDraw, entry.stack(), sx + unit, rowY + unit, 16.0F * unit);

                        if (hovered) {
                            catDraw.addRectFilled(sx + unit, rowY + unit, sx + slot - unit, rowY + slot - unit,
                                    TabImGui.colorU32(SLOT_HOVER));
                            if (selected != null) {
                                ImGuiWidgets.tooltip(
                                        entry.stack().getHoverName(),
                                        Component.translatable("tab_assembler.editor.custom_tabs.click_add")
                                                .withStyle(ChatFormatting.GRAY)
                                );
                                if (ImGui.isMouseClicked(ImGuiMouseButton.Left)) {
                                    renamingEntryIndex = -1;
                                    pendingCatalogItemPress = new PendingCatalogItemDrag(
                                            selected.id(), entry.id(), entry.stack().copy(),
                                            ImGui.getMousePosX(), ImGui.getMousePosY());
                                }
                            } else {
                                ImGuiItems.tooltip(entry.stack());
                            }
                        }
                        ImGui.popID();
                    }

                    ImGui.setCursorScreenPos(rowX, rowY + slot);
                }
            });
        }
        ImGuiWidgets.endChild();
        ImGui.popStyleColor();
    }

    private void handleDragUpdates(@Nullable CustomTab selected, float unit, RenderPass pass) {
        if (pass.isBackdrop() || selected == null) {
            cancelDrag();
            return;
        }

        float mx = ImGui.getMousePosX();
        float my = ImGui.getMousePosY();
        float threshold = 3.0F * unit;
        Set<Integer> collapsed = collapsedSet(selected.id());

        // 1. Preview item drag (reorder) / click (remove)
        if (pendingPreviewItemPress != null) {
            if (!selected.id().equals(pendingPreviewItemPress.tabId())) {
                pendingPreviewItemPress = null;
            } else if (ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                float dx = mx - pendingPreviewItemPress.pressX();
                float dy = my - pendingPreviewItemPress.pressY();
                if (dx * dx + dy * dy >= threshold * threshold) {
                    previewDragBackup = new ArrayList<>(selected.entries());
                    previewCollapsedBackup = new HashSet<>(collapsed);
                    draggingPreviewTabId = selected.id();
                    draggingPreviewEntryIndex = pendingPreviewItemPress.entryIndex();
                    draggingPreviewStack = pendingPreviewItemPress.stack();
                    pendingPreviewItemPress = null;
                }
            } else {
                int removeIdx = pendingPreviewItemPress.entryIndex();
                pendingPreviewItemPress = null;
                removeEntry(selected.entries(), collapsed, removeIdx);
            }
        }

        if (draggingPreviewEntryIndex >= 0) {
            if (!selected.id().equals(draggingPreviewTabId) || draggingPreviewEntryIndex >= selected.entries().size()) {
                cancelDrag();
            } else {
                ImDrawList fg = ImGui.getForegroundDrawList();
                ImGuiItems.draw(fg, draggingPreviewStack, mx - 8.0F * unit, my - 8.0F * unit, 16.0F * unit);
                if (!ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                    draggingPreviewTabId = null;
                    draggingPreviewEntryIndex = -1;
                    draggingPreviewStack = ItemStack.EMPTY;
                    previewDragBackup = null;
                    previewCollapsedBackup = null;
                }
            }
        }

        // 2. Catalog item drag / click
        if (pendingCatalogItemPress != null) {
            if (!selected.id().equals(pendingCatalogItemPress.tabId())) {
                pendingCatalogItemPress = null;
            } else if (ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                float dx = mx - pendingCatalogItemPress.pressX();
                float dy = my - pendingCatalogItemPress.pressY();
                if (dx * dx + dy * dy >= threshold * threshold) {
                    draggingCatalogItem = pendingCatalogItemPress;
                    pendingCatalogItemPress = null;
                }
            } else {
                ResourceLocation clickedId = pendingCatalogItemPress.itemId();
                pendingCatalogItemPress = null;
                selected.entries().add(CustomTab.Entry.item(clickedId));
            }
        }

        if (draggingCatalogItem != null) {
            if (!selected.id().equals(draggingCatalogItem.tabId())) {
                draggingCatalogItem = null;
            } else {
                ImDrawList fg = ImGui.getForegroundDrawList();
                ImGuiItems.draw(fg, draggingCatalogItem.stack(), mx - 8.0F * unit, my - 8.0F * unit, 16.0F * unit);
                if (!ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                    if (catalogDropEntryIndex >= 0) {
                        int insertIdx = Math.min(selected.entries().size(), catalogDropEntryIndex);
                        insertEntry(selected.entries(), collapsed, insertIdx,
                                CustomTab.Entry.item(draggingCatalogItem.itemId()));
                    }
                    draggingCatalogItem = null;
                }
            }
        }

        // 3. Category divider drag (new or move) / click (append or start rename)
        if (pendingCategoryPress != null) {
            if (!selected.id().equals(pendingCategoryPress.tabId())) {
                pendingCategoryPress = null;
            } else if (ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                float dx = mx - pendingCategoryPress.pressX();
                float dy = my - pendingCategoryPress.pressY();
                if (dx * dx + dy * dy >= threshold * threshold) {
                    draggingCategory = pendingCategoryPress;
                    pendingCategoryPress = null;
                }
            } else {
                PendingCategoryDrag clicked = pendingCategoryPress;
                pendingCategoryPress = null;
                if (clicked.isNew()) {
                    int newIdx = selected.entries().size();
                    selected.entries().add(CustomTab.Entry.category(CustomTab.DEFAULT_CATEGORY_NAME));
                    startCategoryRename(selected.id(), newIdx, CustomTab.DEFAULT_CATEGORY_NAME);
                } else if (clicked.existingEntryIndex() >= 0 && clicked.existingEntryIndex() < selected.entries().size()) {
                    startCategoryRename(selected.id(), clicked.existingEntryIndex(), clicked.label());
                }
            }
        }

        if (draggingCategory != null) {
            if (!selected.id().equals(draggingCategory.tabId())) {
                draggingCategory = null;
            } else {
                drawDraggedCategoryGhost(ImGui.getForegroundDrawList(), draggingCategory.label(), mx, my, unit);
                if (!ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                    if (categoryDropEntryIndex >= 0) {
                        if (draggingCategory.isNew()) {
                            int insertIdx = Math.min(selected.entries().size(), categoryDropEntryIndex);
                            insertEntry(selected.entries(), collapsed, insertIdx,
                                    CustomTab.Entry.category(CustomTab.DEFAULT_CATEGORY_NAME));
                            startCategoryRename(selected.id(), insertIdx, CustomTab.DEFAULT_CATEGORY_NAME);
                        } else {
                            int fromIdx = draggingCategory.existingEntryIndex();
                            if (fromIdx >= 0 && fromIdx < selected.entries().size()) {
                                int toIdx = categoryDropEntryIndex > fromIdx
                                        ? categoryDropEntryIndex - 1
                                        : categoryDropEntryIndex;
                                toIdx = Math.max(0, Math.min(selected.entries().size() - 1, toIdx));
                                if (toIdx != fromIdx) {
                                    moveEntry(selected.entries(), collapsed, fromIdx, toIdx);
                                }
                            }
                        }
                    }
                    draggingCategory = null;
                }
            }
        }
    }

    private static int cellAt(float offset, float cellSize, int cellCount) {
        return Math.max(0, Math.min(cellCount - 1, (int) Math.floor(offset / cellSize)));
    }

    private void startCategoryRename(ResourceLocation tabId, int entryIndex, String currentName) {
        renamingTabId = tabId;
        renamingEntryIndex = entryIndex;
        renameCategoryField.set(currentName);
        focusRenameField = true;
    }

    private static List<PreviewRow> buildPreviewRows(List<CustomTab.Entry> entries, Set<Integer> collapsed,
                                                     int minVisibleRows) {
        List<PreviewRow> rows = new ArrayList<>();
        int[] currentSlots = new int[PREVIEW_COLS];
        Arrays.fill(currentSlots, -1);
        int currentCount = 0;
        int currentRowStart = 0;
        boolean sectionCollapsed = false;
        boolean justSawExpandedCategory = false;
        int afterExpandedCategoryIdx = 0;
        PreviewRow activeCollapsedCategoryRow = null;

        for (int i = 0; i < entries.size(); i++) {
            CustomTab.Entry entry = entries.get(i);
            if (entry.isCategory()) {
                if (activeCollapsedCategoryRow != null) {
                    activeCollapsedCategoryRow.rowEndEntryIndex = i;
                    activeCollapsedCategoryRow = null;
                }
                if (currentCount > 0) {
                    rows.add(PreviewRow.items(currentSlots, currentCount, currentRowStart, i));
                    currentSlots = new int[PREVIEW_COLS];
                    Arrays.fill(currentSlots, -1);
                    currentCount = 0;
                } else if (justSawExpandedCategory) {
                    int[] empty = new int[PREVIEW_COLS];
                    Arrays.fill(empty, -1);
                    rows.add(PreviewRow.items(empty, 0, afterExpandedCategoryIdx, i));
                }

                boolean isCollapsed = collapsed.contains(i);
                PreviewRow catRow = PreviewRow.category(i, entry.displayCategoryName(), isCollapsed, i, i + 1);
                rows.add(catRow);
                sectionCollapsed = isCollapsed;
                if (isCollapsed) {
                    activeCollapsedCategoryRow = catRow;
                    justSawExpandedCategory = false;
                } else {
                    justSawExpandedCategory = true;
                    afterExpandedCategoryIdx = i + 1;
                }
                currentRowStart = i + 1;
            } else if (!sectionCollapsed) {
                justSawExpandedCategory = false;
                if (currentCount == 0) {
                    currentRowStart = i;
                }
                currentSlots[currentCount++] = i;
                if (currentCount == PREVIEW_COLS) {
                    rows.add(PreviewRow.items(currentSlots, PREVIEW_COLS, currentRowStart, i + 1));
                    currentSlots = new int[PREVIEW_COLS];
                    Arrays.fill(currentSlots, -1);
                    currentCount = 0;
                    currentRowStart = i + 1;
                }
            }
        }

        if (activeCollapsedCategoryRow != null) {
            activeCollapsedCategoryRow.rowEndEntryIndex = entries.size();
        }
        if (currentCount > 0) {
            rows.add(PreviewRow.items(currentSlots, currentCount, currentRowStart, entries.size()));
        } else if (justSawExpandedCategory) {
            int[] empty = new int[PREVIEW_COLS];
            Arrays.fill(empty, -1);
            rows.add(PreviewRow.items(empty, 0, afterExpandedCategoryIdx, entries.size()));
        }

        int targetRows = Math.max(minVisibleRows, rows.size() + 1);
        while (rows.size() < targetRows) {
            int[] empty = new int[PREVIEW_COLS];
            Arrays.fill(empty, -1);
            rows.add(PreviewRow.items(empty, 0, entries.size(), entries.size()));
        }
        return rows;
    }

    private static void insertEntry(List<CustomTab.Entry> entries, Set<Integer> collapsed, int index, CustomTab.Entry entry) {
        entries.add(index, entry);
        if (!collapsed.isEmpty()) {
            Set<Integer> shifted = new HashSet<>();
            for (int categoryIdx : collapsed) {
                shifted.add(categoryIdx >= index ? categoryIdx + 1 : categoryIdx);
            }
            collapsed.clear();
            collapsed.addAll(shifted);
        }
    }

    private static void removeEntry(List<CustomTab.Entry> entries, Set<Integer> collapsed, int index) {
        if (index < 0 || index >= entries.size()) {
            return;
        }
        entries.remove(index);
        if (!collapsed.isEmpty()) {
            Set<Integer> shifted = new HashSet<>();
            for (int categoryIdx : collapsed) {
                if (categoryIdx < index) {
                    shifted.add(categoryIdx);
                } else if (categoryIdx > index) {
                    shifted.add(categoryIdx - 1);
                }
            }
            collapsed.clear();
            collapsed.addAll(shifted);
        }
    }

    private static void moveEntry(List<CustomTab.Entry> entries, Set<Integer> collapsed, int from, int to) {
        if (from == to || from < 0 || from >= entries.size() || to < 0 || to >= entries.size()) {
            return;
        }
        boolean wasCollapsed = collapsed.contains(from);
        CustomTab.Entry moved = entries.remove(from);
        entries.add(to, moved);

        if (!collapsed.isEmpty()) {
            Set<Integer> shifted = new HashSet<>();
            for (int categoryIdx : collapsed) {
                if (categoryIdx == from) {
                    continue;
                }
                int idx = categoryIdx > from ? categoryIdx - 1 : categoryIdx;
                if (idx >= to) {
                    idx++;
                }
                shifted.add(idx);
            }
            if (wasCollapsed) {
                shifted.add(to);
            }
            collapsed.clear();
            collapsed.addAll(shifted);
        }
    }

    private static void drawCollapsedChevron(ImDrawList drawList, float x, float y, float unit, int color) {
        drawList.addRectFilled(x + unit, y - unit, x + 2.0F * unit, y, color);
        drawList.addRectFilled(x + 2.0F * unit, y, x + 3.0F * unit, y + unit, color);
        drawList.addRectFilled(x + 3.0F * unit, y + unit, x + 4.0F * unit, y + 2.0F * unit, color);
        drawList.addRectFilled(x + 2.0F * unit, y + 2.0F * unit, x + 3.0F * unit, y + 3.0F * unit, color);
        drawList.addRectFilled(x + unit, y + 3.0F * unit, x + 2.0F * unit, y + 4.0F * unit, color);
    }

    private static void drawExpandedChevron(ImDrawList drawList, float x, float y, float unit, int color) {
        drawList.addRectFilled(x, y, x + unit, y + unit, color);
        drawList.addRectFilled(x + 4.0F * unit, y, x + 5.0F * unit, y + unit, color);
        drawList.addRectFilled(x + unit, y + unit, x + 2.0F * unit, y + 2.0F * unit, color);
        drawList.addRectFilled(x + 3.0F * unit, y + unit, x + 4.0F * unit, y + 2.0F * unit, color);
        drawList.addRectFilled(x + 2.0F * unit, y + 2.0F * unit, x + 3.0F * unit, y + 3.0F * unit, color);
    }

    private static void drawDraggedCategoryGhost(ImDrawList fg, String label, float mx, float my, float unit) {
        float pillW = 110.0F * unit;
        float pillH = 18.0F * unit;
        float gx = mx - pillW * 0.5F;
        float gy = my - pillH * 0.5F;

        ImGuiSprite.of(TabImGui.SPRITE_TAB_TILE_HOVERED).draw(fg, gx, gy, pillW, pillH);
        drawExpandedChevron(fg, gx + 5.0F * unit, gy + 7.0F * unit, unit,
                TabImGui.colorU32(TabImGui.DARK_TEXT, 1.0F));
        ImGuiText text = ImGuiText.of(Component.literal(label).withStyle(ChatFormatting.BOLD))
                .withColor(TabImGui.DARK_TEXT);
        float textX = gx + 13.0F * unit;
        text.draw(fg, textX, gy + (pillH - text.height()) * 0.5F);
        float lineStart = textX + text.width() + 4.0F * unit;
        float lineEnd = gx + pillW - 5.0F * unit;
        if (lineStart < lineEnd) {
            fg.addRectFilled(lineStart, gy + pillH * 0.5F, lineEnd, gy + pillH * 0.5F + unit,
                    TabImGui.colorU32(CATEGORY_LINE_COLOR, 1.0F));
        }
    }

    private void ensureCatalogLoaded() {
        if (catalogLoaded) {
            return;
        }
        catalogLoaded = true;
        allCatalog.clear();

        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(), true, mc.level.registryAccess());
        }

        Set<Item> seen = new LinkedHashSet<>();
        for (ItemStack stack : CreativeModeTabs.searchTab().getDisplayItems()) {
            if (stack.isEmpty() || stack.getItem() == Items.AIR) {
                continue;
            }
            if (seen.add(stack.getItem())) {
                addCatalogItem(stack.getItem());
            }
        }
        for (Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR && seen.add(item)) {
                addCatalogItem(item);
            }
        }
        refreshCatalogFilter();
    }

    private void addCatalogItem(Item item) {
        ResourceLocation id = RegistryCompat.getItemId(item);
        ItemStack stack = new ItemStack(item);
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        allCatalog.add(new CatalogEntry(id, stack, name, id.toString().toLowerCase(Locale.ROOT)));
    }

    private void refreshCatalogFilter() {
        String query = itemSearch.get().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            filteredCatalog = allCatalog;
            return;
        }
        List<CatalogEntry> matches = new ArrayList<>();
        for (CatalogEntry entry : allCatalog) {
            if (entry.searchName().contains(query) || entry.searchId().contains(query)) {
                matches.add(entry);
            }
        }
        filteredCatalog = matches;
    }
}
