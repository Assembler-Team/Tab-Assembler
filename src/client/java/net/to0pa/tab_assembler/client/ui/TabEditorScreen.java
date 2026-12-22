package net.to0pa.tab_assembler.client.ui;

import com.macuguita.assembler_core.client.api.ImGuiScaling;
import com.macuguita.assembler_core.client.api.ImGuiScreen;
import com.macuguita.assembler_core.client.api.anim.SmoothScroll;
import com.macuguita.assembler_core.client.api.render.ImGuiItems;
import com.macuguita.assembler_core.client.api.render.ImGuiSprite;
import com.macuguita.assembler_core.client.api.render.ImGuiText;
import com.macuguita.assembler_core.client.api.theme.ImGuiTheme;
import com.macuguita.assembler_core.client.api.widget.ImGuiButton;
import com.macuguita.assembler_core.client.api.widget.ImGuiButtonStyle;
import com.macuguita.assembler_core.client.api.widget.ImGuiPanel;
import com.macuguita.assembler_core.client.api.widget.ImGuiWidgets;
import com.macuguita.imgui.ImDrawList;
import com.macuguita.imgui.ImGui;
import com.macuguita.imgui.flag.ImGuiCol;
import com.macuguita.imgui.flag.ImGuiCond;
import com.macuguita.imgui.flag.ImGuiKey;
import com.macuguita.imgui.flag.ImGuiMouseButton;
import com.macuguita.imgui.flag.ImGuiStyleVar;
import com.macuguita.imgui.flag.ImGuiWindowFlags;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.to0pa.tab_assembler.client.data.RegistryCompat;
import net.to0pa.tab_assembler.client.data.TabGroup;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TabEditorScreen extends ImGuiScreen implements TabImGui.Backdrop {
    private static final String POPUP_DELETE = "##tab_assembler_delete_group";
    private static final String POPUP_RESET = "##tab_assembler_reset_defaults";
    private static final String ADD_CARD_KEY = "__tab_assembler_add_card__";

    // +2px padding around the group card (6px pad -> 6 + 24 + 4 + 24 + 4 + 24 + 6 = 92)
    private static final float CARD_W = 92.0F;
    private static final float HEADER_H = 38.0F;
    private static final float HEADER_CONTENT_GAP = 2.0F;
    private static final float CARD_PAD = 6.0F;
    private static final float TAB_FRAME_TOP_PAD = 7.0F;
    private static final float TILE_SIZE = 24.0F;
    private static final float TILE_GAP = 4.0F;
    private static final float CARD_GAP = 6.0F;
    private static final int TILES_PER_ROW = 3;
    private static final float ANIM_SPEED = 20.0F;
    private static final float PANEL_FADE_DURATION = 0.18F;
    private static final float CARD_ENTER_BASE_DELAY = 0.03F;
    private static final float CARD_ENTER_STAGGER = 0.032F;
    private static final float CARD_ENTER_DURATION = 0.24F;

    private final Screen parent;
    private final List<TabGroup> workingGroups;
    private final Set<CreativeModeTab> activeTabs;
    private final SmoothScroll scroll = SmoothScroll.create();
    private final long openStartNanos = System.nanoTime();

    // Smooth home-screen animation positions (in scroll-content-relative coordinates)
    private final Map<String, AnimPos> groupAnim = new HashMap<>();
    private final Map<ResourceLocation, AnimPos> tabAnim = new HashMap<>();

    private @Nullable List<TabGroup> dragBackup;

    // Tab drag state
    private @Nullable DragTab pendingTabPress;
    private @Nullable DragTab draggingTab;

    // Group reorder state
    private @Nullable String pendingGroupDragId;
    private float pendingGroupDragX;
    private float pendingGroupDragY;
    private @Nullable String draggingGroupId;
    private @Nullable String clickMovingGroupId;

    // Popup state
    private int pendingDeleteIndex = -1;
    private boolean openDeletePopup;
    private boolean openResetPopup;

    private @Nullable Runnable pendingAction;

    private static final class AnimPos {
        float x;
        float y;
        boolean initialized;

        void approach(float targetX, float targetY, float alpha) {
            if (!initialized) {
                x = targetX;
                y = targetY;
                initialized = true;
            } else {
                x += (targetX - x) * alpha;
                y += (targetY - y) * alpha;
                if (Math.abs(targetX - x) < 0.25F) {
                    x = targetX;
                }
                if (Math.abs(targetY - y) < 0.25F) {
                    y = targetY;
                }
            }
        }

        void snap(float nx, float ny) {
            x = nx;
            y = ny;
            initialized = true;
        }
    }

    private record DragTab(ResourceLocation tabId, ItemStack icon, Component title,
                           float pressX, float pressY) {
    }

    private static final class CardLayout {
        final int groupIndex;
        final TabGroup group;
        final float relX;
        final float relY;
        final float headerH;
        final float contentRelY;
        final float contentH;
        final float totalH;
        final List<ResourceLocation> visibleTabs;

        CardLayout(int groupIndex, TabGroup group, float relX, float relY,
                   float headerH, float contentRelY, float contentH, float totalH,
                   List<ResourceLocation> visibleTabs) {
            this.groupIndex = groupIndex;
            this.group = group;
            this.relX = relX;
            this.relY = relY;
            this.headerH = headerH;
            this.contentRelY = contentRelY;
            this.contentH = contentH;
            this.totalH = totalH;
            this.visibleTabs = visibleTabs;
        }
    }

    private record GridLayout(List<CardLayout> cards, float addRelX, float addRelY, float totalHeight) {
    }

    public TabEditorScreen(Screen parent) {
        super(Component.translatable("tab_assembler.editor.title"));
        this.parent = parent;
        this.workingGroups = TabGroupManager.get().copyGroupsForEditing();
        this.activeTabs = new HashSet<>(CreativeModeTabs.tabs());
    }

    @Override
    public ImGuiTheme theme() {
        return TabImGui.THEME;
    }

    @Override
    public boolean drawsBackground() {
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        if (draggingTab != null || draggingGroupId != null || clickMovingGroupId != null) {
            return false;
        }
        return super.shouldCloseOnEsc();
    }

    @Override
    public void renderImGuiBackdrop() {
        renderMainWindow(true);
    }

    @Override
    public void renderImGui() {
        if (ImGui.isKeyPressed(ImGuiKey.Escape)) {
            if (draggingTab != null || draggingGroupId != null) {
                cancelActiveDrag();
            } else if (clickMovingGroupId != null) {
                clickMovingGroupId = null;
            }
        }

        renderMainWindow(false);

        if (pendingAction != null) {
            Runnable action = pendingAction;
            pendingAction = null;
            action.run();
        }
    }

    private void renderMainWindow(boolean backdropOnly) {
        float unit = ImGuiScaling.guiPixel();
        float displayW = ImGui.getIO().getDisplaySizeX();
        float displayH = ImGui.getIO().getDisplaySizeY();

        float pad = 8.0F * unit;
        float cardW = CARD_W * unit;
        float cardGap = CARD_GAP * unit;
        float scrollbarW = 12.0F * unit;

        float maxWinW = Math.min(displayW - 16.0F * unit, 4.0F * cardW + 3.0F * cardGap + scrollbarW + pad * 2.0F + 6.0F * unit);
        float maxWinH = Math.min(displayH - 16.0F * unit, 260.0F * unit);
        float winW = Math.max(cardW * 2.0F + cardGap + scrollbarW + pad * 2.0F, maxWinW);
        float winH = Math.max(160.0F * unit, maxWinH);

        float winX = (float) Math.floor((displayW - winW) * 0.5F / unit) * unit;
        float winY = (float) Math.floor((displayH - winH) * 0.5F / unit) * unit;

        boolean animations = TabGroupManager.get().animationsEnabled();
        float openElapsed = (backdropOnly || !animations)
                ? 10.0F
                : Math.max(0.0F, (System.nanoTime() - openStartNanos) / 1_000_000_000.0F);
        float panelAlpha = (backdropOnly || !animations) ? 1.0F : easeOutCubic(openElapsed / PANEL_FADE_DURATION);

        ImGui.setNextWindowPos(winX, winY, ImGuiCond.Always);
        ImGui.setNextWindowSize(winW, winH, ImGuiCond.Always);

        ImGui.pushStyleVar(ImGuiStyleVar.Alpha, Math.max(0.02F, panelAlpha));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, pad, pad);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 4.0F * unit, 4.0F * unit);

        int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoSavedSettings
                | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse;
        if (backdropOnly) {
            flags |= TabImGui.BACKDROP_FLAGS;
        }

        if (ImGuiPanel.LIGHT.begin("##tab_assembler_editor", flags)) {
            float innerW = winW - pad * 2.0F;

            ImGuiWidgets.title(title);
            float afterTitleY = ImGui.getCursorPosY();
            float settingsSize = 16.0F * unit;
            float settingsX = pad + innerW - settingsSize;
            float settingsY = pad;
            Component hint = clickMovingGroupId != null
                    ? Component.translatable("tab_assembler.editor.move_group_placing")
                    : Component.translatable("tab_assembler.editor.drag_hint");
            ImGuiText hintText = ImGuiText.of(hint).withColor(clickMovingGroupId != null ? 0x993300 : 0x555555);
            ImGui.sameLine();
            float hintX = settingsX - 6.0F * unit - hintText.width();
            if (hintX > ImGui.getCursorPosX() + 6.0F * unit) {
                ImGui.setCursorPosX(hintX);
                ImGui.setCursorPosY(ImGui.getCursorPosY() + 2.0F * unit);
                hintText.submit();
            }
            ImGui.setCursorPos(settingsX, settingsY);
            if (ImGuiWidgets.iconButton(TabImGui.ICON_SETTINGS,
                    Component.translatable("tab_assembler.editor.settings")) && !backdropOnly) {
                clickMovingGroupId = null;
                pendingAction = () -> {
                    if (minecraft != null) {
                        minecraft.setScreen(new SettingsScreen(this));
                    }
                };
            }
            ImGui.setCursorPos(pad, Math.max(afterTitleY, settingsY + settingsSize + 4.0F * unit));

            float footerH = 22.0F * unit;
            float gridH = Math.max(60.0F * unit, ImGui.getContentRegionAvailY() - footerH - 4.0F * unit);

            int cols = Math.max(1, (int) Math.floor((innerW - scrollbarW + cardGap) / (cardW + cardGap)));
            cols = Math.min(cols, 4);

            float dt = Math.min(0.05F, Math.max(0.0F, ImGui.getIO().getDeltaTime()));
            float animAlpha = animations ? 1.0F - (float) Math.exp(-ANIM_SPEED * dt) : 1.0F;

            ImGui.pushStyleColor(ImGuiCol.ChildBg, TabImGui.colorU32(0x00000000));
            if (ImGui.beginChild("##groups_scroll", innerW, gridH, false, ImGuiWindowFlags.NoScrollWithMouse)) {
                scroll.apply();
                float originX = ImGui.getCursorScreenPosX();
                float originY = ImGui.getCursorScreenPosY();

                GridLayout layout = computeGridLayout(cols, cardW, cardGap, unit);

                if (!backdropOnly) {
                    boolean reflowed = updateLiveReflow(layout, originX, originY, cardW, cardGap, unit);
                    if (reflowed) {
                        layout = computeGridLayout(cols, cardW, cardGap, unit);
                    }
                }

                renderAnimatedGrid(layout, originX, originY, cardW, unit, animAlpha, openElapsed, panelAlpha, backdropOnly, animations);

                ImGui.setCursorScreenPos(originX, originY + layout.totalHeight());
                ImGui.dummy(cols * cardW + Math.max(0, cols - 1) * cardGap, 2.0F * unit);

                if (!backdropOnly) {
                    handleDragUpdates(originX, originY, unit);
                }
            }
            ImGui.endChild();
            ImGui.popStyleColor();

            renderFooter(pad, innerW, unit, backdropOnly);

            if (!backdropOnly) {
                renderPopups();
            }
        }
        ImGuiPanel.LIGHT.end();
        ImGui.popStyleVar(3);
    }

    private GridLayout computeGridLayout(int cols, float cardW, float cardGap, float unit) {
        float headerH = HEADER_H * unit;
        float gap = HEADER_CONTENT_GAP * unit;
        float cardPad = CARD_PAD * unit;
        float topPad = TAB_FRAME_TOP_PAD * unit;
        float tileSize = TILE_SIZE * unit;
        float tileGap = TILE_GAP * unit;

        List<CardLayout> cards = new ArrayList<>(workingGroups.size());
        int totalItems = workingGroups.size() + 1;
        int rowCount = (totalItems + cols - 1) / cols;

        float curRelY = 0.0F;
        float addRelX = 0.0F;
        float addRelY = 0.0F;

        for (int row = 0; row < rowCount; row++) {
            float rowHeight = 0.0F;
            for (int col = 0; col < cols; col++) {
                int idx = row * cols + col;
                if (idx >= totalItems) {
                    break;
                }
                float relX = col * (cardW + cardGap);
                if (idx < workingGroups.size()) {
                    TabGroup group = workingGroups.get(idx);
                    List<ResourceLocation> visible = collectDisplayableTabs(group);
                    int tileRows = Math.max(1, (visible.size() + TILES_PER_ROW - 1) / TILES_PER_ROW);
                    float contentH = topPad + cardPad + tileRows * tileSize + (tileRows - 1) * tileGap;
                    float contentRelY = curRelY + headerH + gap;
                    float totalH = headerH + gap + contentH;
                    cards.add(new CardLayout(idx, group, relX, curRelY, headerH, contentRelY, contentH, totalH, visible));
                    if (totalH > rowHeight) {
                        rowHeight = totalH;
                    }
                } else {
                    addRelX = relX;
                    addRelY = curRelY;
                    if (headerH > rowHeight) {
                        rowHeight = headerH;
                    }
                }
            }
            curRelY += rowHeight + cardGap;
        }

        return new GridLayout(cards, addRelX, addRelY, curRelY);
    }

    private boolean updateLiveReflow(GridLayout layout, float originX, float originY, float cardW, float cardGap, float unit) {
        float mouseRelX = ImGui.getMousePosX() - originX;
        float mouseRelY = ImGui.getMousePosY() - originY;
        float margin = cardGap * 0.5F;

        if (draggingTab != null) {
            ResourceLocation draggedId = draggingTab.tabId();
            CardLayout hoveredCard = null;
            for (CardLayout card : layout.cards()) {
                if (mouseRelX >= card.relX - margin && mouseRelX <= card.relX + cardW + margin
                        && mouseRelY >= card.relY - margin && mouseRelY <= card.relY + card.totalH + margin) {
                    hoveredCard = card;
                    break;
                }
            }
            if (hoveredCard == null) {
                return false;
            }

            float cardPad = CARD_PAD * unit;
            float topPad = TAB_FRAME_TOP_PAD * unit;
            float tileSize = TILE_SIZE * unit;
            float tileGap = TILE_GAP * unit;
            float step = tileSize + tileGap;

            int currentGroupIdx = findGroupIndexOfTab(draggedId);
            int currentVisibleIdx = currentGroupIdx == hoveredCard.groupIndex
                    ? hoveredCard.visibleTabs.indexOf(draggedId)
                    : -1;

            int targetVisibleCount = hoveredCard.visibleTabs.size();
            int maxSlot = currentGroupIdx == hoveredCard.groupIndex
                    ? Math.max(0, targetVisibleCount - 1)
                    : targetVisibleCount;

            int targetSlot;
            if (mouseRelY < hoveredCard.contentRelY) {
                targetSlot = 0;
            } else {
                float localX = mouseRelX - (hoveredCard.relX + cardPad);
                float localY = mouseRelY - (hoveredCard.contentRelY + topPad);
                int col = Math.max(0, Math.min(TILES_PER_ROW - 1, (int) Math.floor(localX / step)));
                int row = Math.max(0, (int) Math.floor(localY / step));
                targetSlot = Math.max(0, Math.min(maxSlot, row * TILES_PER_ROW + col));
            }

            if (currentGroupIdx != hoveredCard.groupIndex || currentVisibleIdx != targetSlot) {
                moveTabToVisibleSlot(currentGroupIdx, draggedId, hoveredCard.groupIndex, targetSlot);
                return true;
            }
            return false;
        }

        if (draggingGroupId != null) {
            int currentIdx = findGroupIndexById(draggingGroupId);
            if (currentIdx < 0) {
                return false;
            }
            float inset = 4.0F * unit;
            for (CardLayout card : layout.cards()) {
                if (card.groupIndex == currentIdx) {
                    continue;
                }
                float hitH = Math.max(card.headerH + 34.0F * unit, Math.min(card.totalH, layout.cards().get(currentIdx).totalH));
                if (mouseRelX >= card.relX + inset && mouseRelX <= card.relX + cardW - inset
                        && mouseRelY >= card.relY && mouseRelY <= card.relY + hitH) {
                    moveGroup(currentIdx, card.groupIndex);
                    return true;
                }
            }
        }

        return false;
    }

    private void renderAnimatedGrid(GridLayout layout, float originX, float originY, float cardW, float unit,
                                    float animAlpha, float openElapsed, float panelAlpha, boolean backdropOnly, boolean animations) {
        for (CardLayout card : layout.cards()) {
            AnimPos pos = groupAnim.computeIfAbsent(card.group.id(), k -> new AnimPos());
            pos.approach(card.relX, card.relY, animAlpha);

            float enterRaw = cardEnterProgress(card.groupIndex, openElapsed, backdropOnly || !animations);
            if (enterRaw <= 0.005F) {
                continue;
            }
            float cardAlpha = panelAlpha * easeOutCubic(enterRaw);
            float dropOffset = -(1.0F - easeOutBack(enterRaw, 0.85F)) * 12.0F * unit;

            float drawX = originX + pos.x;
            float drawY = originY + pos.y + dropOffset;
            ImGui.pushStyleVar(ImGuiStyleVar.Alpha, Math.max(0.01F, cardAlpha));
            renderGroupCard(card, drawX, drawY, originX, originY, cardW, unit, animAlpha, cardAlpha, backdropOnly);
            ImGui.popStyleVar();
        }

        AnimPos addPos = groupAnim.computeIfAbsent(ADD_CARD_KEY, k -> new AnimPos());
        addPos.approach(layout.addRelX(), layout.addRelY(), animAlpha);
        float addRaw = cardEnterProgress(layout.cards().size(), openElapsed, backdropOnly || !animations);
        if (addRaw > 0.005F) {
            float addAlpha = panelAlpha * easeOutCubic(addRaw);
            float addDrop = -(1.0F - easeOutBack(addRaw, 0.85F)) * 12.0F * unit;
            ImGui.pushStyleVar(ImGuiStyleVar.Alpha, Math.max(0.01F, addAlpha));
            renderAddCard(originX + addPos.x, originY + addPos.y + addDrop, cardW, unit, backdropOnly);
            ImGui.popStyleVar();
        }
    }

    private static float cardEnterProgress(int index, float openElapsed, boolean backdropOnly) {
        if (backdropOnly) {
            return 1.0F;
        }
        float delay = CARD_ENTER_BASE_DELAY + Math.min(index, 12) * CARD_ENTER_STAGGER;
        float t = (openElapsed - delay) / CARD_ENTER_DURATION;
        return Math.max(0.0F, Math.min(1.0F, t));
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0F - Math.max(0.0F, Math.min(1.0F, t));
        return 1.0F - inv * inv * inv;
    }

    private static float easeOutBack(float t, float overshoot) {
        float c = Math.max(0.0F, Math.min(1.0F, t));
        float c3 = overshoot + 1.0F;
        float inv = c - 1.0F;
        return 1.0F + c3 * inv * inv * inv + overshoot * inv * inv;
    }

    private void renderGroupCard(CardLayout card, float x, float y, float originX, float originY,
                                 float cardW, float unit, float animAlpha, float cardAlpha, boolean backdropOnly) {
        ImDrawList drawList = ImGui.getWindowDrawList();
        TabGroup group = card.group;
        int groupIndex = card.groupIndex;
        float headerH = card.headerH;
        float gap = HEADER_CONTENT_GAP * unit;
        float cardPad = CARD_PAD * unit;
        float topPad = TAB_FRAME_TOP_PAD * unit;
        float tileSize = TILE_SIZE * unit;
        float tileGap = TILE_GAP * unit;
        float contentH = card.contentH;
        float totalH = card.totalH;

        // While dragging a group, leave its target slot completely empty so surrounding cards slide cleanly
        if (group.id().equals(draggingGroupId)) {
            return;
        }

        boolean isClickMovingSource = group.id().equals(clickMovingGroupId);

        // 1. Header box
        ImGuiSprite.of(TabImGui.SPRITE_GROUP_CARD).withAlpha(cardAlpha).draw(drawList, x, y, cardW, headerH);

        float previewSize = 26.0F * unit;
        TabImGui.drawGroupPreview(drawList, x + cardPad, y + cardPad, previewSize, group.color(), group.iconStack(), unit, cardAlpha);

        float infoX = x + cardPad + previewSize + 2.0F * unit;
        float infoW = Math.max(1.0F, cardW - (infoX - x) - cardPad);
        ImGuiText nameText = ImGuiText.of(group.displayName())
                .withColor(TabImGui.LIGHT_TEXT)
                .withAlpha(cardAlpha)
                .scrolling(infoW);
        nameText.draw(drawList, infoX, y + cardPad);

        if (!backdropOnly && clickMovingGroupId != null && !isClickMovingSource
                && ImGui.isMouseHoveringRect(x, y, x + cardW, y + totalH)
                && ImGui.isMouseClicked(ImGuiMouseButton.Left)) {
            int from = findGroupIndexById(clickMovingGroupId);
            clickMovingGroupId = null;
            if (from >= 0) {
                moveGroup(from, groupIndex);
            }
        }

        float btnSize = 16.0F * unit;
        float btnGap = 2.0F * unit;
        float btnY = y + headerH - cardPad - btnSize;

        ImGui.pushID("group_" + group.id());

        // Button 1: Move / Reorder
        ImGui.setCursorScreenPos(infoX, btnY);
        boolean moveClicked = ImGuiWidgets.iconButton(TabImGui.ICON_MOVE,
                Component.translatable("tab_assembler.editor.move_group"));
        if (!backdropOnly && ImGui.isItemHovered() && ImGui.isMouseClicked(ImGuiMouseButton.Left)
                && draggingTab == null && draggingGroupId == null) {
            pendingGroupDragId = group.id();
            pendingGroupDragX = ImGui.getMousePosX();
            pendingGroupDragY = ImGui.getMousePosY();
        }
        if (!backdropOnly && moveClicked && draggingGroupId == null) {
            if (clickMovingGroupId == null) {
                clickMovingGroupId = group.id();
            } else if (clickMovingGroupId.equals(group.id())) {
                clickMovingGroupId = null;
            } else {
                int from = findGroupIndexById(clickMovingGroupId);
                clickMovingGroupId = null;
                if (from >= 0) {
                    moveGroup(from, groupIndex);
                }
            }
        }

        // Button 2: Edit (name, icon, color)
        ImGui.setCursorScreenPos(infoX + btnSize + btnGap, btnY);
        if (ImGuiWidgets.iconButton(TabImGui.ICON_EDIT,
                Component.translatable("tab_assembler.editor.edit_group")) && !backdropOnly) {
            clickMovingGroupId = null;
            pendingAction = () -> {
                if (minecraft != null) {
                    minecraft.setScreen(new GroupEditScreen(this, group));
                }
            };
        }

        // Button 3: Delete (with confirmation popup)
        ImGui.setCursorScreenPos(infoX + (btnSize + btnGap) * 2.0F, btnY);
        boolean canDelete = workingGroups.size() > 1;
        if (!canDelete) {
            ImGui.beginDisabled();
        }
        boolean deleteClicked = ImGuiWidgets.iconButton(TabImGui.ICON_TRASH,
                canDelete
                        ? Component.translatable("tab_assembler.editor.delete_group")
                        : Component.translatable("tab_assembler.editor.delete_disabled"));
        if (!canDelete) {
            ImGui.endDisabled();
        }
        if (!backdropOnly && canDelete && deleteClicked) {
            clickMovingGroupId = null;
            pendingDeleteIndex = groupIndex;
            openDeletePopup = true;
        }

        // 2. Content tabs box using the custom tab_frame texture
        float contentY = y + headerH + gap;
        ImGuiSprite.of(TabImGui.SPRITE_TAB_FRAME).withAlpha(cardAlpha).draw(drawList, x, contentY, cardW, contentH);

        if (card.visibleTabs.isEmpty()) {
            ImGuiText emptyText = ImGuiText.of(Component.translatable("tab_assembler.editor.empty_group"))
                    .withColor(TabImGui.MUTED_TEXT).withAlpha(cardAlpha);
            emptyText.draw(drawList,
                    x + (cardW - emptyText.width()) * 0.5F,
                    contentY + (contentH - emptyText.height()) * 0.5F);
        } else {
            for (int t = 0; t < card.visibleTabs.size(); t++) {
                ResourceLocation tabId = card.visibleTabs.get(t);
                CreativeModeTab tab = RegistryCompat.getTab(tabId);
                ItemStack icon = tab != null ? tab.getIconItem() : new ItemStack(Items.BARRIER);
                Component tabName = tab != null ? tab.getDisplayName() : Component.literal(tabId.toString());

                int col = t % TILES_PER_ROW;
                int row = t / TILES_PER_ROW;
                float targetRelX = (x - originX) + cardPad + col * (tileSize + tileGap);
                float targetRelY = (contentY - originY) + topPad + row * (tileSize + tileGap);

                boolean isBeingDragged = draggingTab != null && draggingTab.tabId().equals(tabId);

                AnimPos tPos = tabAnim.computeIfAbsent(tabId, k -> new AnimPos());
                if (isBeingDragged) {
                    // Keep cursor tracking for smooth slide on release; render nothing in the open slot
                    tPos.snap(ImGui.getMousePosX() - originX - tileSize * 0.5F,
                            ImGui.getMousePosY() - originY - tileSize * 0.5F);
                    continue;
                }

                tPos.approach(targetRelX, targetRelY, animAlpha);
                float tx = originX + tPos.x;
                float ty = originY + tPos.y;

                ImGui.setCursorScreenPos(tx, ty);
                ImGui.pushID("tab_" + tabId);
                ImGui.invisibleButton("##tile", tileSize, tileSize);
                boolean hovered = !backdropOnly && ImGui.isItemHovered();

                if (!backdropOnly && hovered && ImGui.isMouseClicked(ImGuiMouseButton.Left)
                        && draggingTab == null && draggingGroupId == null && clickMovingGroupId == null) {
                    pendingTabPress = new DragTab(tabId, icon.copy(), tabName,
                            ImGui.getMousePosX(), ImGui.getMousePosY());
                }

                ResourceLocation tileSprite = hovered && draggingTab == null
                        ? TabImGui.SPRITE_TAB_TILE_HOVERED
                        : TabImGui.SPRITE_TAB_TILE;
                ImGuiSprite.of(tileSprite).withAlpha(cardAlpha).draw(drawList, tx, ty, tileSize, tileSize);
                ImGuiItems.draw(drawList, icon, tx + 4.0F * unit, ty + 4.0F * unit, 16.0F * unit);

                if (hovered && draggingTab == null && draggingGroupId == null) {
                    ImGuiWidgets.tooltip(
                            tabName,
                            Component.literal(tabId.toString()).withStyle(ChatFormatting.GRAY)
                    );
                }
                ImGui.popID();
            }
        }

        ImGui.popID();
    }

    private void renderAddCard(float x, float y, float cardW, float unit, boolean backdropOnly) {
        float h = HEADER_H * unit;
        ImGui.setCursorScreenPos(x, y);
        if (ImGuiButton.of(Component.translatable("tab_assembler.editor.add_group"))
                .withStyle(ImGuiButtonStyle.NORMAL)
                .withSize(cardW, h)
                .withId("add_group_btn")
                .submit() && !backdropOnly) {
            clickMovingGroupId = null;
            String newId = TabGroupManager.get().nextUniqueGroupId(workingGroups);
            String defaultName = Component.translatable("tab_assembler.group.new").getString();
            TabGroup created = new TabGroup(newId, defaultName, TabGroup.DEFAULT_NEW_ICON,
                    TabGroup.DEFAULT_NEW_COLOR, List.of());
            workingGroups.add(created);
            pendingAction = () -> {
                if (minecraft != null) {
                    minecraft.setScreen(new GroupEditScreen(this, created));
                }
            };
        }
    }

    private void renderFooter(float pad, float innerW, float unit, boolean backdropOnly) {
        float btnH = 18.0F * unit;
        float gap = 4.0F * unit;
        float resetW = 86.0F * unit;
        float cancelW = 54.0F * unit;
        float saveW = 54.0F * unit;

        ImGui.setCursorPosY(ImGui.getWindowHeight() - pad - btnH);
        ImGui.setCursorPosX(pad);

        if (ImGuiButton.of(Component.translatable("tab_assembler.editor.reset"))
                .withStyle(ImGuiButtonStyle.NORMAL)
                .withSize(resetW, btnH)
                .withId("editor_reset")
                .submit() && !backdropOnly) {
            openResetPopup = true;
        }

        float rightStart = pad + Math.max(resetW + gap, innerW - cancelW - saveW - gap);
        ImGui.sameLine();
        ImGui.setCursorPosX(rightStart);
        if (ImGuiButton.of(Component.translatable("tab_assembler.editor.cancel"))
                .withStyle(ImGuiButtonStyle.NORMAL)
                .withSize(cancelW, btnH)
                .withId("editor_cancel")
                .submit() && !backdropOnly) {
            pendingAction = this::onClose;
        }
        ImGui.sameLine(0.0F, gap);
        if (ImGuiButton.of(Component.translatable("tab_assembler.editor.save"))
                .withStyle(ImGuiButtonStyle.PRIMARY)
                .withSize(saveW, btnH)
                .withId("editor_save")
                .submit() && !backdropOnly) {
            pendingAction = () -> {
                TabGroupManager.get().applyEditedGroups(workingGroups);
                onClose();
            };
        }
    }

    private void handleDragUpdates(float originX, float originY, float unit) {
        float mx = ImGui.getMousePosX();
        float my = ImGui.getMousePosY();
        float threshold = 3.0F * unit;

        if (pendingTabPress != null) {
            if (ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                float dx = mx - pendingTabPress.pressX();
                float dy = my - pendingTabPress.pressY();
                if (dx * dx + dy * dy >= threshold * threshold) {
                    saveDragBackup();
                    draggingTab = pendingTabPress;
                    pendingTabPress = null;
                }
            } else {
                pendingTabPress = null;
            }
        }

        // Draw dragged tab cleanly (no shadow) & drop on release
        if (draggingTab != null) {
            float tileSize = TILE_SIZE * unit;
            ImDrawList fg = ImGui.getForegroundDrawList();
            float gx = mx - tileSize * 0.5F;
            float gy = my - tileSize * 0.5F;
            ImGuiSprite.of(TabImGui.SPRITE_TAB_TILE_HOVERED).draw(fg, gx, gy, tileSize, tileSize);
            ImGuiItems.draw(fg, draggingTab.icon(), gx + 4.0F * unit, gy + 4.0F * unit, 16.0F * unit);

            if (!ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                draggingTab = null;
                dragBackup = null;
            }
        }

        if (pendingGroupDragId != null) {
            if (ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                float dx = mx - pendingGroupDragX;
                float dy = my - pendingGroupDragY;
                if (dx * dx + dy * dy >= threshold * threshold) {
                    saveDragBackup();
                    draggingGroupId = pendingGroupDragId;
                    pendingGroupDragId = null;
                    clickMovingGroupId = null;
                }
            } else {
                pendingGroupDragId = null;
            }
        }

        // Draw dragged group card cleanly (no shadow) & drop on release
        if (draggingGroupId != null) {
            int idx = findGroupIndexById(draggingGroupId);
            if (idx >= 0) {
                TabGroup group = workingGroups.get(idx);
                ImDrawList fg = ImGui.getForegroundDrawList();
                float gw = CARD_W * unit;
                float gh = HEADER_H * unit;
                float gx = mx - gw * 0.5F;
                float gy = my - gh * 0.5F;
                ImGuiSprite.of(TabImGui.SPRITE_GROUP_CARD).draw(fg, gx, gy, gw, gh);
                TabImGui.drawGroupPreview(fg, gx + CARD_PAD * unit, gy + CARD_PAD * unit, 26.0F * unit, group.color(), group.iconStack(), unit);
                float dragNameX = gx + (CARD_PAD + 26.0F + 2.0F) * unit;
                float dragNameW = Math.max(1.0F, gw - (dragNameX - gx) - CARD_PAD * unit);
                ImGuiText.of(group.displayName())
                        .withColor(TabImGui.LIGHT_TEXT)
                        .scrolling(dragNameW)
                        .draw(fg, dragNameX, gy + 14.0F * unit);

                if (!ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                    groupAnim.computeIfAbsent(draggingGroupId, k -> new AnimPos())
                            .snap(gx - originX, gy - originY);
                    draggingGroupId = null;
                    dragBackup = null;
                }
            } else {
                draggingGroupId = null;
                dragBackup = null;
            }
        }
    }

    private void saveDragBackup() {
        List<TabGroup> snap = new ArrayList<>(workingGroups.size());
        for (TabGroup g : workingGroups) {
            snap.add(g.copy());
        }
        dragBackup = snap;
    }

    private void cancelActiveDrag() {
        if (dragBackup != null) {
            workingGroups.clear();
            workingGroups.addAll(dragBackup);
            dragBackup = null;
        }
        draggingTab = null;
        pendingTabPress = null;
        draggingGroupId = null;
        pendingGroupDragId = null;
    }

    private void renderPopups() {
        if (openDeletePopup) {
            ImGui.openPopup(POPUP_DELETE);
            openDeletePopup = false;
        }
        if (pendingDeleteIndex >= 0 && pendingDeleteIndex < workingGroups.size()) {
            TabGroup target = workingGroups.get(pendingDeleteIndex);
            Component msg = Component.translatable("tab_assembler.editor.delete_confirm", target.name());
            int res = TabImGui.confirmPopup(
                    POPUP_DELETE,
                    msg,
                    Component.translatable("tab_assembler.editor.confirm_delete"),
                    Component.translatable("tab_assembler.editor.cancel"),
                    true
            );
            if (res == 0) {
                deleteGroup(pendingDeleteIndex);
                pendingDeleteIndex = -1;
            } else if (res == 1) {
                pendingDeleteIndex = -1;
            }
        }

        if (openResetPopup) {
            ImGui.openPopup(POPUP_RESET);
            openResetPopup = false;
        }
        int resetRes = TabImGui.confirmPopup(
                POPUP_RESET,
                Component.translatable("tab_assembler.editor.reset_confirm"),
                Component.translatable("tab_assembler.editor.confirm_reset"),
                Component.translatable("tab_assembler.editor.cancel"),
                true
        );
        if (resetRes == 0) {
            workingGroups.clear();
            workingGroups.addAll(TabGroupManager.get().createDefaultGroups());
            clickMovingGroupId = null;
            TabGroupManager.get().resolveDefaultGroupsAsync(resolved -> {
                if (minecraft != null && minecraft.screen == this) {
                    workingGroups.clear();
                    workingGroups.addAll(resolved);
                    groupAnim.clear();
                    tabAnim.clear();
                }
            });
        }
    }

    private List<ResourceLocation> collectDisplayableTabs(TabGroup group) {
        List<ResourceLocation> result = new ArrayList<>();
        for (ResourceLocation tabId : group.tabs()) {
            CreativeModeTab tab = RegistryCompat.getTab(tabId);
            if (tab != null && !TabGroupManager.isSpecialTab(tab) && activeTabs.contains(tab)) {
                result.add(tabId);
            }
        }
        return result;
    }

    private int findGroupIndexOfTab(ResourceLocation tabId) {
        for (int i = 0; i < workingGroups.size(); i++) {
            if (workingGroups.get(i).tabs().contains(tabId)) {
                return i;
            }
        }
        return -1;
    }

    private int findGroupIndexById(String groupId) {
        for (int i = 0; i < workingGroups.size(); i++) {
            if (workingGroups.get(i).id().equals(groupId)) {
                return i;
            }
        }
        return -1;
    }

    private void moveTabToVisibleSlot(int fromGroupIdx, ResourceLocation tabId, int toGroupIdx, int visibleTargetIdx) {
        if (fromGroupIdx < 0 || fromGroupIdx >= workingGroups.size()
                || toGroupIdx < 0 || toGroupIdx >= workingGroups.size()) {
            return;
        }
        TabGroup from = workingGroups.get(fromGroupIdx);
        TabGroup to = workingGroups.get(toGroupIdx);
        if (!from.tabs().remove(tabId)) {
            return;
        }
        if (visibleTargetIdx < 0) {
            to.tabs().add(tabId);
            return;
        }
        int visibleSeen = 0;
        int insertPos = to.tabs().size();
        for (int i = 0; i < to.tabs().size(); i++) {
            CreativeModeTab existing = RegistryCompat.getTab(to.tabs().get(i));
            if (existing != null && !TabGroupManager.isSpecialTab(existing) && activeTabs.contains(existing)) {
                if (visibleSeen == visibleTargetIdx) {
                    insertPos = i;
                    break;
                }
                visibleSeen++;
            }
        }
        to.tabs().add(insertPos, tabId);
    }

    private void moveGroup(int fromIndex, int toIndex) {
        if (fromIndex < 0 || fromIndex >= workingGroups.size()
                || toIndex < 0 || toIndex >= workingGroups.size()
                || fromIndex == toIndex) {
            return;
        }
        TabGroup moved = workingGroups.remove(fromIndex);
        workingGroups.add(toIndex, moved);
    }

    private void deleteGroup(int index) {
        if (workingGroups.size() <= 1 || index < 0 || index >= workingGroups.size()) {
            return;
        }
        TabGroup removed = workingGroups.remove(index);
        TabGroup fallback = null;
        for (TabGroup g : workingGroups) {
            if (TabGroupManager.MISC_GROUP_ID.equals(g.id())) {
                fallback = g;
                break;
            }
        }
        if (fallback == null) {
            fallback = workingGroups.get(0);
        }
        for (ResourceLocation tabId : removed.tabs()) {
            if (!fallback.tabs().contains(tabId)) {
                fallback.tabs().add(tabId);
            }
        }
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }
}
