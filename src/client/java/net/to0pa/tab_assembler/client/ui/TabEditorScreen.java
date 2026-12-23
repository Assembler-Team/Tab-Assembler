package net.to0pa.tab_assembler.client.ui;

import com.macuguita.assembler_core.client.api.ImGuiScaling;
import com.macuguita.assembler_core.client.api.ImGuiScreen;
import com.macuguita.assembler_core.client.api.picker.ImGuiPickerScreen;
import com.macuguita.assembler_core.client.api.render.ImGuiItems;
import com.macuguita.assembler_core.client.api.render.ImGuiSprite;
import com.macuguita.assembler_core.client.api.render.ImGuiText;
import com.macuguita.assembler_core.client.api.theme.ImGuiTheme;
import com.macuguita.assembler_core.client.api.widget.ImGuiButton;
import com.macuguita.assembler_core.client.api.widget.ImGuiButtonStyle;
import com.macuguita.assembler_core.client.api.widget.ImGuiPanel;
import com.macuguita.assembler_core.client.api.widget.ImGuiPanelTabs;
import com.macuguita.assembler_core.client.api.widget.ImGuiWidgets;
import com.macuguita.imgui.ImDrawList;
import com.macuguita.imgui.ImGui;
import com.macuguita.imgui.flag.ImGuiCol;
import com.macuguita.imgui.flag.ImGuiCond;
import com.macuguita.imgui.flag.ImGuiKey;
import com.macuguita.imgui.flag.ImGuiMouseButton;
import com.macuguita.imgui.flag.ImGuiStyleVar;
import com.macuguita.imgui.flag.ImGuiWindowFlags;
import com.macuguita.imgui.type.ImString;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.to0pa.tab_assembler.client.data.CustomTab;
import net.to0pa.tab_assembler.client.data.RegistryCompat;
import net.to0pa.tab_assembler.client.data.TabGroup;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class TabEditorScreen extends ImGuiScreen implements TabImGui.Backdrop, ImGuiPickerScreen.Backdrop {
    private static final String POPUP_DELETE = "##tab_assembler_delete_group";
    private static final String POPUP_DELETE_CUSTOM_TAB = "##tab_assembler_delete_custom_tab";
    private static final String POPUP_COPY_TAB = "##tab_assembler_copy_tab";
    private static final String POPUP_RESET = "##tab_assembler_reset_defaults";
    private static final String ADD_CARD_KEY = "__tab_assembler_add_card__";
    private static final String HIDDEN_CARD_KEY = "__tab_assembler_hidden_card__";
    private static final int HIDDEN_GROUP_INDEX = -2;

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
    private static final float HEADER_OVERLAP = 3.0F;
    private static final float PAGE_TAB_WIDTH = 104.0F;
    private static final float ANIM_SPEED = 20.0F;
    private static final float PANEL_FADE_DURATION = 0.18F;
    private static final float CARD_ENTER_BASE_DELAY = 0.03F;
    private static final float CARD_ENTER_STAGGER = 0.032F;
    private static final float CARD_ENTER_DURATION = 0.24F;

    private final Screen parent;
    private final List<TabGroup> workingGroups;
    private final List<ResourceLocation> workingHiddenTabs;
    private final List<CustomTab> workingCustomTabs;
    private final CustomTabsPanel customTabsPanel;
    private final Set<CreativeModeTab> activeTabs;
    private final ImGuiPanelTabs pageTabs = new ImGuiPanelTabs("tab_assembler_editor");
    private final List<ImGuiPanelTabs.Tab> pageTabList = List.of(
            ImGuiPanelTabs.tab(Component.translatable("tab_assembler.editor.tab.groups")),
            ImGuiPanelTabs.tab(Component.translatable("tab_assembler.editor.tab.custom_tabs"))
    );
    private float brandTitleHeight = 13.5F;
    private final long openStartNanos = System.nanoTime();

    // Smooth home-screen animation positions (in scroll-content-relative coordinates)
    private final Map<String, AnimPos> groupAnim = new HashMap<>();
    private final Map<ResourceLocation, AnimPos> tabAnim = new HashMap<>();

    private @Nullable List<TabGroup> dragBackup;
    private @Nullable List<ResourceLocation> dragHiddenBackup;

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
    private @Nullable ResourceLocation pendingDeleteCustomTabId;
    private boolean openDeleteCustomTabPopup;
    private boolean openCopyTabPopup;
    private boolean anyPopupOpen;
    private final ImString copyTabSearch = new ImString(64);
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
        final @Nullable TabGroup group;
        final float relX;
        final float relY;
        final float headerH;
        final float contentRelY;
        final float contentH;
        final float totalH;
        final List<ResourceLocation> visibleTabs;

        CardLayout(int groupIndex, @Nullable TabGroup group, float relX, float relY,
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

    private record GridLayout(List<CardLayout> cards, float addRelX, float addRelY,
                              CardLayout hiddenCard, float totalHeight) {
    }

    public TabEditorScreen(Screen parent) {
        super(Component.translatable("tab_assembler.editor.title"));
        this.parent = parent;
        this.workingGroups = TabGroupManager.get().copyGroupsForEditing();
        this.workingHiddenTabs = TabGroupManager.get().copyHiddenTabsForEditing();
        this.workingCustomTabs = TabGroupManager.get().copyCustomTabsForEditing();
        this.customTabsPanel = new CustomTabsPanel(this.workingCustomTabs);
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
        if (draggingTab != null || draggingGroupId != null || clickMovingGroupId != null
                || customTabsPanel.isInteracting()
                || anyPopupOpen) {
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
            if (customTabsPanel.isInteracting()) {
                customTabsPanel.cancelInteraction();
            } else if (draggingTab != null || draggingGroupId != null) {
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
        float scrollbarW = 6.0F * unit;
        float settingsSize = 16.0F * unit;

        float maxWinW = Math.min(displayW - 16.0F * unit, 4.0F * cardW + 3.0F * cardGap + scrollbarW + pad * 2.0F + 2.0F * unit);
        float maxWinH = Math.min(displayH - 16.0F * unit, 280.0F * unit);
        float winW = Math.max(cardW * 2.0F + cardGap + scrollbarW + pad * 2.0F, maxWinW);
        float winH = Math.max(180.0F * unit, maxWinH);

        float winX = (float) Math.floor((displayW - winW) * 0.5F / unit) * unit;
        float winY = (float) Math.floor((displayH - winH) * 0.5F / unit) * unit;

        float logoSize = 16.0F * unit;
        float logoGap = 5.0F * unit;
        float headerRowH = Math.max(16.0F, brandTitleHeight);
        float darkHeaderH = (float) Math.floor((pad + headerRowH * unit + 4.0F * unit + ImGuiPanelTabs.HEIGHT * unit) / unit) * unit;
        float panelTop = winY + darkHeaderH;
        float bodyH = Math.max(120.0F * unit, winH - darkHeaderH);

        boolean animations = TabGroupManager.get().animationsEnabled();
        float openElapsed = (backdropOnly || !animations)
                ? 10.0F
                : Math.max(0.0F, (System.nanoTime() - openStartNanos) / 1_000_000_000.0F);
        float panelAlpha = (backdropOnly || !animations) ? 1.0F : easeOutCubic(openElapsed / PANEL_FADE_DURATION);

        ImGui.pushStyleVar(ImGuiStyleVar.Alpha, Math.max(0.02F, panelAlpha));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, pad, pad);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 4.0F * unit, 4.0F * unit);

        int baseFlags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoSavedSettings
                | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse;
        int flags = backdropOnly ? (baseFlags | TabImGui.BACKDROP_FLAGS) : baseFlags;

        // 1. Dark header bar behind the light panel, holding the brand logo, title, and settings icon
        int headerFlags = flags | ImGuiWindowFlags.NoBringToFrontOnFocus | ImGuiWindowFlags.NoFocusOnAppearing;
        ImGui.setNextWindowPos(winX, winY, ImGuiCond.Always);
        ImGui.setNextWindowSize(winW, darkHeaderH + HEADER_OVERLAP * unit, ImGuiCond.Always);
        if (ImGuiPanel.MENU.begin("##tab_assembler_editor_header", headerFlags)) {
            float settingsX = winW - pad - settingsSize;
            float settingsY = darkHeaderH - settingsSize - 3.0F * unit;

            ImDrawList headerDraw = ImGui.getWindowDrawList();
            float headerRowScreenX = ImGui.getCursorScreenPosX();
            float headerRowScreenY = ImGui.getCursorScreenPosY();
            ImGuiSprite.of(TabImGui.SPRITE_MASCOT)
                    .withAlpha(panelAlpha)
                    .draw(headerDraw,
                            headerRowScreenX,
                            headerRowScreenY + (headerRowH * unit - logoSize) * 0.5F,
                            logoSize,
                            logoSize);

            float titleOffsetY = Math.max(0.0F, (headerRowH - brandTitleHeight) * 0.5F * unit);
            ImGui.setCursorPos(pad + logoSize + logoGap, pad + titleOffsetY);
            ImGuiWidgets.title(Component.translatable("tab_assembler.editor.brand_title"),
                    Math.max(1.0F, winW - pad * 2.0F - logoSize - logoGap - settingsSize - 6.0F * unit));
            if (ImGui.getItemRectSizeY() > 0.0F) {
                brandTitleHeight = ImGui.getItemRectSizeY() / unit;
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
        }
        ImGuiPanel.MENU.end();

        // 2. Page tabs sticking out above the light panel's top edge
        float tabsLeft = winX + pad;
        float maxTabsW = Math.max(1.0F, winW - pad * 2.0F - settingsSize - 8.0F * unit);
        float tabsWidth = Math.min(pageTabList.size() * PAGE_TAB_WIDTH * unit, maxTabsW);
        int tabFlags = backdropOnly ? TabImGui.BACKDROP_FLAGS : ImGuiWindowFlags.None;
        if (pageTabs.buttons(tabsLeft, panelTop, tabsWidth, pageTabList.size(), tabFlags) && !backdropOnly) {
            cancelActiveDrag();
            customTabsPanel.cancelInteraction();
            clickMovingGroupId = null;
        }

        // 3. Light main panel
        ImGui.setNextWindowPos(winX, panelTop, ImGuiCond.Always);
        ImGui.setNextWindowSize(winW, bodyH, ImGuiCond.Always);
        if (ImGuiPanel.LIGHT.begin("##tab_assembler_editor", flags)) {
            pageTabs.draw(tabsLeft, panelTop, tabsWidth, pageTabList);

            float innerW = winW - pad * 2.0F;
            float footerH = 22.0F * unit;

            if (pageTabs.selected() == 0) {
                float subHeaderY = ImGui.getCursorPosY();
                ImGuiText subTitle = ImGuiText.of(title.copy().withStyle(ChatFormatting.BOLD))
                        .withColor(TabImGui.DARK_TEXT);
                subTitle.submit();

                Component hint = clickMovingGroupId != null
                        ? Component.translatable("tab_assembler.editor.move_group_placing")
                        : Component.translatable("tab_assembler.editor.drag_hint");
                ImGuiText hintText = ImGuiText.of(hint).withColor(clickMovingGroupId != null ? 0x993300 : 0x555555);
                ImGui.sameLine();
                float hintX = pad + innerW - hintText.width();
                if (hintX > ImGui.getCursorPosX() + 6.0F * unit) {
                    ImGui.setCursorPosX(hintX);
                    hintText.submit();
                }
                ImGui.setCursorPos(pad, subHeaderY + Math.max(subTitle.height(), hintText.height()) + 4.0F * unit);

                float gridH = Math.max(60.0F * unit, ImGui.getContentRegionAvailY() - footerH - 4.0F * unit);

                int cols = Math.max(1, (int) Math.floor((innerW - scrollbarW + cardGap) / (cardW + cardGap)));
                cols = Math.min(cols, 4);

                float dt = Math.min(0.05F, Math.max(0.0F, ImGui.getIO().getDeltaTime()));
                float animAlpha = animations ? 1.0F - (float) Math.exp(-ANIM_SPEED * dt) : 1.0F;

                ImGui.pushStyleColor(ImGuiCol.ChildBg, TabImGui.colorU32(0x00000000));
                int childFlags = backdropOnly
                        ? (ImGuiWindowFlags.NoInputs | ImGuiWindowFlags.NoScrollWithMouse)
                        : ImGuiWindowFlags.None;
                if (ImGuiWidgets.beginChild("##groups_scroll", innerW, gridH, childFlags)) {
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
                ImGuiWidgets.endChild();
                ImGui.popStyleColor();
            } else {
                float pageBodyH = Math.max(60.0F * unit, ImGui.getContentRegionAvailY() - footerH - 4.0F * unit);
                customTabsPanel.render(this, pad, innerW, pageBodyH, unit, backdropOnly,
                        action -> pendingAction = action,
                        this::requestDeleteCustomTab);
            }

            renderFooter(pad, innerW, unit, backdropOnly);

            if (!backdropOnly) {
                renderPopups(unit);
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
        int totalItems = workingGroups.size() + 2;
        int rowCount = (totalItems + cols - 1) / cols;

        float curRelY = 0.0F;
        float addRelX = 0.0F;
        float addRelY = 0.0F;
        CardLayout hiddenCard = null;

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
                    List<ResourceLocation> visible = collectDisplayableTabs(group.tabs());
                    int tileRows = Math.max(1, (visible.size() + TILES_PER_ROW - 1) / TILES_PER_ROW);
                    float contentH = topPad + cardPad + tileRows * tileSize + (tileRows - 1) * tileGap;
                    float contentRelY = curRelY + headerH + gap;
                    float totalH = headerH + gap + contentH;
                    cards.add(new CardLayout(idx, group, relX, curRelY, headerH, contentRelY, contentH, totalH, visible));
                    if (totalH > rowHeight) {
                        rowHeight = totalH;
                    }
                } else if (idx == workingGroups.size()) {
                    List<ResourceLocation> visibleHidden = collectDisplayableTabs(workingHiddenTabs);
                    int tileRows = Math.max(1, (visibleHidden.size() + TILES_PER_ROW - 1) / TILES_PER_ROW);
                    float contentH = topPad + cardPad + tileRows * tileSize + (tileRows - 1) * tileGap;
                    float contentRelY = curRelY + headerH + gap;
                    float totalH = headerH + gap + contentH;
                    hiddenCard = new CardLayout(HIDDEN_GROUP_INDEX, null, relX, curRelY, headerH, contentRelY, contentH, totalH, visibleHidden);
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

        if (hiddenCard == null) {
            List<ResourceLocation> visibleHidden = collectDisplayableTabs(workingHiddenTabs);
            float contentH = topPad + cardPad + tileSize;
            hiddenCard = new CardLayout(HIDDEN_GROUP_INDEX, null, 0.0F, curRelY, headerH, curRelY + headerH + gap, contentH, headerH + gap + contentH, visibleHidden);
        }

        return new GridLayout(cards, addRelX, addRelY, hiddenCard, curRelY);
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
                CardLayout hidden = layout.hiddenCard();
                if (mouseRelX >= hidden.relX - margin && mouseRelX <= hidden.relX + cardW + margin
                        && mouseRelY >= hidden.relY - margin && mouseRelY <= hidden.relY + hidden.totalH + margin) {
                    hoveredCard = hidden;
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

        CardLayout hidden = layout.hiddenCard();
        AnimPos hiddenPos = groupAnim.computeIfAbsent(HIDDEN_CARD_KEY, k -> new AnimPos());
        hiddenPos.approach(hidden.relX, hidden.relY, animAlpha);
        float hiddenRaw = cardEnterProgress(layout.cards().size(), openElapsed, backdropOnly || !animations);
        if (hiddenRaw > 0.005F) {
            float hiddenAlpha = panelAlpha * easeOutCubic(hiddenRaw);
            float hiddenDrop = -(1.0F - easeOutBack(hiddenRaw, 0.85F)) * 12.0F * unit;
            ImGui.pushStyleVar(ImGuiStyleVar.Alpha, Math.max(0.01F, hiddenAlpha));
            renderHiddenCard(hidden, originX + hiddenPos.x, originY + hiddenPos.y + hiddenDrop,
                    originX, originY, cardW, unit, animAlpha, hiddenAlpha, backdropOnly);
            ImGui.popStyleVar();
        }

        AnimPos addPos = groupAnim.computeIfAbsent(ADD_CARD_KEY, k -> new AnimPos());
        addPos.approach(layout.addRelX(), layout.addRelY(), animAlpha);
        float addRaw = cardEnterProgress(layout.cards().size() + 1, openElapsed, backdropOnly || !animations);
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
        renderTabFrameContent(drawList, card.visibleTabs, x, contentY, originX, originY, cardW, contentH,
                unit, animAlpha, cardAlpha, backdropOnly, "tab_assembler.editor.empty_group");

        ImGui.popID();
    }

    private void renderHiddenCard(CardLayout card, float x, float y, float originX, float originY,
                                  float cardW, float unit, float animAlpha, float cardAlpha, boolean backdropOnly) {
        ImDrawList drawList = ImGui.getWindowDrawList();
        float headerH = card.headerH;
        float gap = HEADER_CONTENT_GAP * unit;
        float contentH = card.contentH;

        ImGui.pushID("group_hidden");

        // 1. Dashed header box with centered "hidden" label
        boolean dragHovered = !backdropOnly && draggingTab != null
                && ImGui.isMouseHoveringRect(x, y, x + cardW, y + card.totalH);
        int dashColor = TabImGui.colorU32(dragHovered ? 0x555555 : 0x7A7A7A, cardAlpha);
        drawDashedRect(drawList, x, y, cardW, headerH, unit, dashColor);

        ImGuiText hiddenLabel = ImGuiText.of(Component.translatable("tab_assembler.editor.hidden"))
                .withColor(TabImGui.DARK_TEXT)
                .withAlpha(cardAlpha);
        hiddenLabel.draw(drawList,
                x + (cardW - hiddenLabel.width()) * 0.5F,
                y + (headerH - hiddenLabel.height()) * 0.5F);

        // 2. Content tabs box using the custom tab_frame texture
        float contentY = y + headerH + gap;
        renderTabFrameContent(drawList, card.visibleTabs, x, contentY, originX, originY, cardW, contentH,
                unit, animAlpha, cardAlpha, backdropOnly, "tab_assembler.editor.empty_hidden");

        ImGui.popID();
    }

    private static void drawDashedRect(ImDrawList drawList, float x, float y, float w, float h, float unit, int color) {
        float t = unit;
        float dash = 6.0F * unit;
        float gap = 4.0F * unit;
        float step = dash + gap;

        float x1 = x + w;
        float y1 = y + h;

        // Top & bottom dashed edges (symmetric with crisp corner pieces)
        drawDashedHorizontal(drawList, x, x1, y, t, dash, step, color);
        drawDashedHorizontal(drawList, x, x1, y1 - t, t, dash, step, color);

        // Left & right dashed edges
        drawDashedVertical(drawList, y, y1, x, t, dash, step, color);
        drawDashedVertical(drawList, y, y1, x1 - t, t, dash, step, color);
    }

    private static void drawDashedHorizontal(ImDrawList drawList, float startX, float endX, float y,
                                             float thickness, float dash, float step, int color) {
        float length = endX - startX;
        if (length <= dash) {
            drawList.addRectFilled(startX, y, endX, y + thickness, color);
            return;
        }
        int segments = Math.max(2, Math.round((length + (step - dash)) / step));
        float actualGap = (length - segments * dash) / (segments - 1);
        float cur = startX;
        for (int i = 0; i < segments; i++) {
            float segEnd = (i == segments - 1) ? endX : Math.min(endX, cur + dash);
            drawList.addRectFilled(cur, y, segEnd, y + thickness, color);
            cur += dash + actualGap;
        }
    }

    private static void drawDashedVertical(ImDrawList drawList, float startY, float endY, float x,
                                           float thickness, float dash, float step, int color) {
        float length = endY - startY;
        if (length <= dash) {
            drawList.addRectFilled(x, startY, x + thickness, endY, color);
            return;
        }
        int segments = Math.max(2, Math.round((length + (step - dash)) / step));
        float actualGap = (length - segments * dash) / (segments - 1);
        float cur = startY;
        for (int i = 0; i < segments; i++) {
            float segEnd = (i == segments - 1) ? endY : Math.min(endY, cur + dash);
            drawList.addRectFilled(x, cur, x + thickness, segEnd, color);
            cur += dash + actualGap;
        }
    }

    private void renderTabFrameContent(ImDrawList drawList, List<ResourceLocation> visibleTabs,
                                       float x, float contentY, float originX, float originY,
                                       float cardW, float contentH, float unit, float animAlpha,
                                       float cardAlpha, boolean backdropOnly, String emptyLangKey) {
        float cardPad = CARD_PAD * unit;
        float topPad = TAB_FRAME_TOP_PAD * unit;
        float tileSize = TILE_SIZE * unit;
        float tileGap = TILE_GAP * unit;

        ImGuiSprite.of(TabImGui.SPRITE_TAB_FRAME).withAlpha(cardAlpha).draw(drawList, x, contentY, cardW, contentH);

        if (visibleTabs.isEmpty()) {
            ImGuiText emptyText = ImGuiText.of(Component.translatable(emptyLangKey))
                    .withColor(TabImGui.MUTED_TEXT).withAlpha(cardAlpha);
            emptyText.draw(drawList,
                    x + (cardW - emptyText.width()) * 0.5F,
                    contentY + (contentH - emptyText.height()) * 0.5F);
            return;
        }

        for (int t = 0; t < visibleTabs.size(); t++) {
            ResourceLocation tabId = visibleTabs.get(t);
            CustomTab workingCustom = findWorkingCustomTab(tabId);
            CreativeModeTab tab = workingCustom == null ? RegistryCompat.getTab(tabId) : null;
            ItemStack icon = workingCustom != null
                    ? workingCustom.iconStack()
                    : (tab != null ? tab.getIconItem() : new ItemStack(Items.BARRIER));
            Component tabName = workingCustom != null
                    ? workingCustom.displayName()
                    : (tab != null ? tab.getDisplayName() : Component.literal(tabId.toString()));

            int col = t % TILES_PER_ROW;
            int row = t / TILES_PER_ROW;
            float targetRelX = (x - originX) + cardPad + col * (tileSize + tileGap);
            float targetRelY = (contentY - originY) + topPad + row * (tileSize + tileGap);

            boolean isBeingDragged = draggingTab != null && draggingTab.tabId().equals(tabId);

            AnimPos tPos = tabAnim.computeIfAbsent(tabId, k -> new AnimPos());
            if (isBeingDragged) {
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

            boolean isHovered = hovered && draggingTab == null;
            ResourceLocation tileSprite = workingCustom != null
                    ? (isHovered ? TabImGui.SPRITE_CUSTOM_TAB_TILE_HOVERED : TabImGui.SPRITE_CUSTOM_TAB_TILE)
                    : (isHovered ? TabImGui.SPRITE_TAB_TILE_HOVERED : TabImGui.SPRITE_TAB_TILE);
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

        float footerY = ImGui.getWindowHeight() - pad - btnH;
        float rightStart = pad + Math.max(resetW + gap, innerW - cancelW - saveW - gap);

        if (pageTabs.selected() == 0) {
            ImGui.setCursorPos(pad, footerY);
            if (ImGuiButton.of(Component.translatable("tab_assembler.editor.reset"))
                    .withStyle(ImGuiButtonStyle.NORMAL)
                    .withSize(resetW, btnH)
                    .withId("editor_reset")
                    .submit() && !backdropOnly) {
                openResetPopup = true;
            }
            ImGui.sameLine();
            ImGui.setCursorPosX(rightStart);
        } else {
            float addW = 46.0F * unit;
            float copyW = 64.0F * unit;
            ImGui.setCursorPos(pad, footerY);
            if (ImGuiButton.of(Component.translatable("tab_assembler.editor.add_group"))
                    .withStyle(ImGuiButtonStyle.NORMAL)
                    .withSize(addW, btnH)
                    .withId("custom_tab_add")
                    .submit() && !backdropOnly) {
                createNewCustomTab();
            }
            ImGui.sameLine(0.0F, gap);
            if (ImGuiButton.of(Component.translatable("tab_assembler.editor.custom_tabs.copy_tab"))
                    .withStyle(ImGuiButtonStyle.NORMAL)
                    .withSize(copyW, btnH)
                    .withId("custom_tab_copy")
                    .submit() && !backdropOnly) {
                copyTabSearch.set("");
                openCopyTabPopup = true;
            }
            ImGui.sameLine();
            ImGui.setCursorPosX(rightStart);
        }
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
                TabGroupManager.get().applyEditedGroups(workingGroups, workingHiddenTabs, workingCustomTabs);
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
            ResourceLocation dragSprite = findWorkingCustomTab(draggingTab.tabId()) != null
                    ? TabImGui.SPRITE_CUSTOM_TAB_TILE_HOVERED
                    : TabImGui.SPRITE_TAB_TILE_HOVERED;
            ImGuiSprite.of(dragSprite).draw(fg, gx, gy, tileSize, tileSize);
            ImGuiItems.draw(fg, draggingTab.icon(), gx + 4.0F * unit, gy + 4.0F * unit, 16.0F * unit);

            if (!ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                draggingTab = null;
                dragBackup = null;
                dragHiddenBackup = null;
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
                    dragHiddenBackup = null;
                }
            } else {
                draggingGroupId = null;
                dragBackup = null;
                dragHiddenBackup = null;
            }
        }
    }

    private void saveDragBackup() {
        List<TabGroup> snap = new ArrayList<>(workingGroups.size());
        for (TabGroup g : workingGroups) {
            snap.add(g.copy());
        }
        dragBackup = snap;
        dragHiddenBackup = new ArrayList<>(workingHiddenTabs);
    }

    private void cancelActiveDrag() {
        if (dragBackup != null) {
            workingGroups.clear();
            workingGroups.addAll(dragBackup);
            dragBackup = null;
        }
        if (dragHiddenBackup != null) {
            workingHiddenTabs.clear();
            workingHiddenTabs.addAll(dragHiddenBackup);
            dragHiddenBackup = null;
        }
        draggingTab = null;
        pendingTabPress = null;
        draggingGroupId = null;
        pendingGroupDragId = null;
    }

    private void renderPopups(float unit) {
        anyPopupOpen = false;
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
            if (res == -1) {
                anyPopupOpen = true;
            } else if (res == 0) {
                deleteGroup(pendingDeleteIndex);
                pendingDeleteIndex = -1;
            } else if (res == 1) {
                pendingDeleteIndex = -1;
            }
        }

        if (openDeleteCustomTabPopup) {
            ImGui.openPopup(POPUP_DELETE_CUSTOM_TAB);
            openDeleteCustomTabPopup = false;
        }
        if (pendingDeleteCustomTabId != null) {
            CustomTab target = findWorkingCustomTab(pendingDeleteCustomTabId);
            if (target == null) {
                pendingDeleteCustomTabId = null;
            } else {
                Component msg = Component.translatable("tab_assembler.editor.custom_tabs.delete_confirm",
                        target.displayName().getString());
                int res = TabImGui.confirmPopup(
                        POPUP_DELETE_CUSTOM_TAB,
                        msg,
                        Component.translatable("tab_assembler.editor.confirm_delete"),
                        Component.translatable("tab_assembler.editor.cancel"),
                        true
                );
                if (res == -1) {
                    anyPopupOpen = true;
                } else if (res == 0) {
                    deleteCustomTab(pendingDeleteCustomTabId);
                    pendingDeleteCustomTabId = null;
                } else if (res == 1) {
                    pendingDeleteCustomTabId = null;
                }
            }
        }

        if (openCopyTabPopup) {
            ImGui.openPopup(POPUP_COPY_TAB);
            openCopyTabPopup = false;
        }
        if (renderCopyTabPopup(unit)) {
            anyPopupOpen = true;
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
        if (resetRes == -1) {
            anyPopupOpen = true;
        } else if (resetRes == 0) {
            workingGroups.clear();
            workingGroups.addAll(TabGroupManager.get().createDefaultGroups());
            workingHiddenTabs.clear();
            clickMovingGroupId = null;
            TabGroupManager.get().resolveDefaultGroupsAsync(resolved -> {
                if (minecraft != null && minecraft.screen == this) {
                    workingGroups.clear();
                    workingGroups.addAll(resolved);
                    workingHiddenTabs.clear();
                    groupAnim.clear();
                    tabAnim.clear();
                }
            });
        }
    }

    private @Nullable CustomTab findWorkingCustomTab(ResourceLocation tabId) {
        for (CustomTab ct : workingCustomTabs) {
            if (ct.id().equals(tabId)) {
                return ct;
            }
        }
        return null;
    }

    private boolean isDisplayableTab(ResourceLocation tabId) {
        if (findWorkingCustomTab(tabId) != null) {
            return true;
        }
        CreativeModeTab tab = RegistryCompat.getTab(tabId);
        return tab != null && !TabGroupManager.isSpecialTab(tab) && activeTabs.contains(tab);
    }

    private boolean renderCopyTabPopup(float unit) {
        float popupW = 248.0F * unit;
        float popupH = 216.0F * unit;
        float pad = 8.0F * unit;
        float gap = 4.0F * unit;
        float innerW = popupW - pad * 2.0F;

        ImGui.setNextWindowPos(ImGui.getIO().getDisplaySizeX() * 0.5F, ImGui.getIO().getDisplaySizeY() * 0.5F,
                ImGuiCond.Always, 0.5F, 0.5F);
        ImGui.setNextWindowSize(popupW, popupH, ImGuiCond.Always);
        ImGui.pushStyleColor(ImGuiCol.ModalWindowDimBg, TabImGui.colorU32(TabImGui.POPUP_SHADE));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, pad, pad);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, gap, gap);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 0.0F);

        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings | ImGuiWindowFlags.NoBackground;
        if (!ImGui.beginPopupModal(POPUP_COPY_TAB, flags)) {
            ImGui.popStyleVar(3);
            ImGui.popStyleColor();
            return false;
        }

        if (ImGui.isKeyPressed(ImGuiKey.Escape)) {
            ImGui.closeCurrentPopup();
            ImGui.endPopup();
            ImGui.popStyleVar(3);
            ImGui.popStyleColor();
            return false;
        }

        ImDrawList drawList = ImGui.getWindowDrawList();
        drawList.pushClipRectFullScreen();
        ImGuiPanel.LIGHT.draw(drawList, ImGui.getWindowPosX(), ImGui.getWindowPosY(),
                ImGui.getWindowWidth(), ImGui.getWindowHeight());
        drawList.popClipRect();

        ImGuiWidgets.title(Component.translatable("tab_assembler.editor.custom_tabs.copy_tab_title"), innerW);

        ImGui.setNextItemWidth(innerW);
        ImGuiWidgets.textField("##copy_tab_search",
                Component.translatable("tab_assembler.editor.custom_tabs.copy_tab_search").getString(),
                copyTabSearch);

        String query = copyTabSearch.get().trim().toLowerCase(Locale.ROOT);
        float btnH = 18.0F * unit;
        float listH = Math.max(60.0F * unit, ImGui.getContentRegionAvailY() - btnH - gap);

        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0);
        if (ImGuiWidgets.beginChild("##copy_tab_list", innerW, listH, ImGuiWindowFlags.None)) {
            ImDrawList listDraw = ImGui.getWindowDrawList();
            float rowW = innerW - 6.0F * unit;
            float rowH = 22.0F * unit;
            float iconSize = 14.0F * unit;
            int idx = 0;

            if (minecraft != null && minecraft.level != null) {
                CreativeModeTabs.tryRebuildTabContents(
                        minecraft.level.enabledFeatures(), true, minecraft.level.registryAccess());
            }

            // 1. Existing vanilla & modded creative tabs
            for (CreativeModeTab tab : CreativeModeTabs.tabs()) {
                if (TabGroupManager.isSpecialTab(tab)) {
                    continue;
                }
                Component displayName = tab.getDisplayName();
                ResourceLocation tabId = RegistryCompat.getTabId(tab);
                String nameLower = displayName.getString().toLowerCase(Locale.ROOT);
                String idLower = tabId != null ? tabId.toString().toLowerCase(Locale.ROOT) : "";
                if (!query.isEmpty() && !nameLower.contains(query) && !idLower.contains(query)) {
                    continue;
                }

                float rx = ImGui.getCursorScreenPosX();
                float ry = ImGui.getCursorScreenPosY();
                ImGui.pushID("copy_src_tab_" + idx++);
                boolean clicked = ImGui.invisibleButton("##copy_row", rowW, rowH);
                boolean hovered = ImGui.isItemHovered();

                ImGuiSprite.of(hovered ? TabImGui.SPRITE_TAB_TILE_HOVERED : TabImGui.SPRITE_TAB_TILE)
                        .draw(listDraw, rx, ry, rowW, rowH);
                ItemStack icon = tab.getIconItem();
                if (!icon.isEmpty()) {
                    ImGuiItems.draw(listDraw, icon, rx + 4.0F * unit, ry + (rowH - iconSize) * 0.5F, iconSize);
                }

                int count = countDistinctItems(tab);
                ImGuiText countText = ImGuiText.of(Component.literal(String.valueOf(count))).withColor(0x666666);
                float countX = rx + rowW - 4.0F * unit - countText.width();
                countText.draw(listDraw, countX, ry + (rowH - countText.height()) * 0.5F);

                float nameX = rx + 4.0F * unit + iconSize + 4.0F * unit;
                float nameW = Math.max(10.0F * unit, countX - nameX - 4.0F * unit);
                ImGuiText nameText = ImGuiText.of(displayName).withColor(TabImGui.DARK_TEXT).scrolling(nameW);
                nameText.draw(listDraw, nameX, ry + (rowH - nameText.height()) * 0.5F);

                if (clicked) {
                    createCustomTabFromCreativeTab(tab);
                    ImGui.closeCurrentPopup();
                }
                ImGui.popID();
            }

            // 2. Existing custom tabs
            for (int i = 0; i < workingCustomTabs.size(); i++) {
                CustomTab ct = workingCustomTabs.get(i);
                Component displayName = ct.displayName();
                String nameLower = displayName.getString().toLowerCase(Locale.ROOT);
                String idLower = ct.id().toString().toLowerCase(Locale.ROOT);
                if (!query.isEmpty() && !nameLower.contains(query) && !idLower.contains(query)) {
                    continue;
                }

                float rx = ImGui.getCursorScreenPosX();
                float ry = ImGui.getCursorScreenPosY();
                ImGui.pushID("copy_src_custom_" + i);
                boolean clicked = ImGui.invisibleButton("##copy_custom_row", rowW, rowH);
                boolean hovered = ImGui.isItemHovered();

                ImGuiSprite.of(hovered ? TabImGui.SPRITE_CUSTOM_TAB_TILE_HOVERED : TabImGui.SPRITE_CUSTOM_TAB_TILE)
                        .draw(listDraw, rx, ry, rowW, rowH);
                ImGuiItems.draw(listDraw, ct.iconStack(), rx + 4.0F * unit, ry + (rowH - iconSize) * 0.5F, iconSize);

                int count = ct.itemCount();
                ImGuiText countText = ImGuiText.of(Component.literal(String.valueOf(count))).withColor(0xFFE5D4);
                float countX = rx + rowW - 4.0F * unit - countText.width();
                countText.draw(listDraw, countX, ry + (rowH - countText.height()) * 0.5F);

                float nameX = rx + 4.0F * unit + iconSize + 4.0F * unit;
                float nameW = Math.max(10.0F * unit, countX - nameX - 4.0F * unit);
                ImGuiText nameText = ImGuiText.of(displayName).withColor(TabImGui.LIGHT_TEXT).scrolling(nameW);
                nameText.draw(listDraw, nameX, ry + (rowH - nameText.height()) * 0.5F);

                if (clicked) {
                    copyCustomTab(ct.id());
                    ImGui.closeCurrentPopup();
                }
                ImGui.popID();
            }
        }
        ImGuiWidgets.endChild();
        ImGui.popStyleColor();

        float cancelW = 60.0F * unit;
        ImGui.setCursorPosX(pad + Math.max(0.0F, innerW - cancelW));
        if (ImGuiButton.of(Component.translatable("tab_assembler.editor.cancel"))
                .withStyle(ImGuiButtonStyle.NORMAL)
                .withSize(cancelW, btnH)
                .withId("copy_tab_cancel")
                .submit()) {
            ImGui.closeCurrentPopup();
        }

        ImGui.endPopup();
        ImGui.popStyleVar(3);
        ImGui.popStyleColor();
        return true;
    }

    private static int countDistinctItems(CreativeModeTab tab) {
        Set<Item> seen = new HashSet<>();
        for (ItemStack stack : tab.getDisplayItems()) {
            if (!stack.isEmpty() && stack.getItem() != Items.AIR) {
                seen.add(stack.getItem());
            }
        }
        return seen.size();
    }

    private void createCustomTabFromCreativeTab(CreativeModeTab sourceTab) {
        ResourceLocation newId = TabGroupManager.get().nextUniqueCustomTabId(workingCustomTabs);
        String name = sourceTab.getDisplayName().getString();
        ItemStack iconStack = sourceTab.getIconItem();
        ResourceLocation iconId = (!iconStack.isEmpty() && iconStack.getItem() != Items.AIR)
                ? RegistryCompat.getItemId(iconStack.getItem())
                : CustomTab.DEFAULT_ICON;

        Set<Item> seen = new LinkedHashSet<>();
        List<CustomTab.Entry> entries = new ArrayList<>();
        for (ItemStack stack : sourceTab.getDisplayItems()) {
            if (stack.isEmpty() || stack.getItem() == Items.AIR) {
                continue;
            }
            if (seen.add(stack.getItem())) {
                entries.add(CustomTab.Entry.item(RegistryCompat.getItemId(stack.getItem())));
            }
        }

        CustomTab created = new CustomTab(newId, name, iconId, entries);
        workingCustomTabs.add(created);
        customTabsPanel.selectTab(created);
        placeNewCustomTabInFallbackGroup(newId);
    }

    private void placeNewCustomTabInFallbackGroup(ResourceLocation newId) {
        TabGroup target = null;
        for (TabGroup g : workingGroups) {
            if (TabGroupManager.MISC_GROUP_ID.equals(g.id())) {
                target = g;
                break;
            }
        }
        if (target == null && !workingGroups.isEmpty()) {
            target = workingGroups.get(workingGroups.size() - 1);
        }
        if (target != null && !target.tabs().contains(newId)) {
            target.tabs().add(newId);
        }
    }

    private void createNewCustomTab() {
        ResourceLocation newId = TabGroupManager.get().nextUniqueCustomTabId(workingCustomTabs);
        String defaultName = Component.translatable("tab_assembler.editor.custom_tabs.new_name",
                workingCustomTabs.size() + 1).getString();
        CustomTab created = new CustomTab(newId, defaultName, CustomTab.DEFAULT_ICON, List.of());
        workingCustomTabs.add(created);
        customTabsPanel.selectTab(created);
        placeNewCustomTabInFallbackGroup(newId);
    }

    private void copyCustomTab(ResourceLocation tabId) {
        int sourceIdx = -1;
        for (int i = 0; i < workingCustomTabs.size(); i++) {
            if (workingCustomTabs.get(i).id().equals(tabId)) {
                sourceIdx = i;
                break;
            }
        }
        if (sourceIdx < 0) {
            return;
        }
        CustomTab source = workingCustomTabs.get(sourceIdx);
        ResourceLocation newId = TabGroupManager.get().nextUniqueCustomTabId(workingCustomTabs);
        String copyName = Component.translatable("tab_assembler.editor.custom_tabs.copy_name",
                source.displayName().getString()).getString();
        CustomTab copy = new CustomTab(newId, copyName, source.iconItem(), new ArrayList<>(source.entries()));
        workingCustomTabs.add(sourceIdx + 1, copy);
        customTabsPanel.selectTab(copy);

        boolean placed = false;
        for (TabGroup g : workingGroups) {
            int tabIdx = g.tabs().indexOf(tabId);
            if (tabIdx >= 0) {
                g.tabs().add(tabIdx + 1, newId);
                placed = true;
                break;
            }
        }
        if (!placed) {
            int hiddenIdx = workingHiddenTabs.indexOf(tabId);
            if (hiddenIdx >= 0) {
                workingHiddenTabs.add(hiddenIdx + 1, newId);
                placed = true;
            }
        }
        if (!placed) {
            placeNewCustomTabInFallbackGroup(newId);
        }
    }

    private void requestDeleteCustomTab(ResourceLocation tabId) {
        if (findWorkingCustomTab(tabId) != null) {
            pendingDeleteCustomTabId = tabId;
            openDeleteCustomTabPopup = true;
        }
    }

    private void deleteCustomTab(ResourceLocation tabId) {
        workingCustomTabs.removeIf(ct -> ct.id().equals(tabId));
        workingHiddenTabs.remove(tabId);
        for (TabGroup g : workingGroups) {
            g.tabs().remove(tabId);
        }
        customTabsPanel.selectTab(workingCustomTabs.isEmpty() ? null : workingCustomTabs.get(0));
    }

    private List<ResourceLocation> collectDisplayableTabs(List<ResourceLocation> tabs) {
        List<ResourceLocation> result = new ArrayList<>();
        for (ResourceLocation tabId : tabs) {
            if (isDisplayableTab(tabId)) {
                result.add(tabId);
            }
        }
        return result;
    }

    private int findGroupIndexOfTab(ResourceLocation tabId) {
        if (workingHiddenTabs.contains(tabId)) {
            return HIDDEN_GROUP_INDEX;
        }
        for (int i = 0; i < workingGroups.size(); i++) {
            if (workingGroups.get(i).tabs().contains(tabId)) {
                return i;
            }
        }
        return -1;
    }

    private @Nullable List<ResourceLocation> tabListForIndex(int groupIndex) {
        if (groupIndex == HIDDEN_GROUP_INDEX) {
            return workingHiddenTabs;
        }
        if (groupIndex >= 0 && groupIndex < workingGroups.size()) {
            return workingGroups.get(groupIndex).tabs();
        }
        return null;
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
        List<ResourceLocation> fromTabs = tabListForIndex(fromGroupIdx);
        List<ResourceLocation> toTabs = tabListForIndex(toGroupIdx);
        if (fromTabs == null || toTabs == null) {
            return;
        }
        if (!fromTabs.remove(tabId)) {
            return;
        }
        if (visibleTargetIdx < 0) {
            toTabs.add(tabId);
            return;
        }
        int visibleSeen = 0;
        int insertPos = toTabs.size();
        for (int i = 0; i < toTabs.size(); i++) {
            if (isDisplayableTab(toTabs.get(i))) {
                if (visibleSeen == visibleTargetIdx) {
                    insertPos = i;
                    break;
                }
                visibleSeen++;
            }
        }
        toTabs.add(insertPos, tabId);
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
