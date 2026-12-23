package net.to0pa.tab_assembler.client.creative;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.to0pa.tab_assembler.TabAssembler;
import net.to0pa.tab_assembler.client.data.TabGroup;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import net.to0pa.tab_assembler.client.ui.TabEditorScreen;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class CreativeTabBarController {
    private static final ResourceLocation TEX_GROUP_TOP_UNSELECTED =
            TabAssembler.id("textures/gui/sprites/group_tab_top_unselected.png");
    private static final ResourceLocation TEX_GROUP_TOP_SELECTED =
            TabAssembler.id("textures/gui/sprites/group_tab_top_selected.png");
    private static final ResourceLocation TEX_GROUP_BOTTOM_UNSELECTED =
            TabAssembler.id("textures/gui/sprites/group_tab_bottom_unselected.png");
    private static final ResourceLocation TEX_GROUP_BOTTOM_SELECTED =
            TabAssembler.id("textures/gui/sprites/group_tab_bottom_selected.png");
    private static final ResourceLocation TEX_BACK_ARROW =
            TabAssembler.id("textures/gui/sprites/group_back_arrow.png");
    private static final ResourceLocation TEX_EDIT_BTN =
            TabAssembler.id("textures/gui/sprites/edit_tabs_button.png");
    private static final ResourceLocation TEX_EDIT_BTN_HL =
            TabAssembler.id("textures/gui/sprites/edit_tabs_button_highlighted.png");

    //? if fabric {
    private static final ResourceLocation TEX_FABRIC_BUTTONS =
            ResourceLocation.fromNamespaceAndPath("fabric", "textures/gui/creative_buttons.png");
    private static final int FABRIC_BTN_X_OFFSET = 171;
    private static final int FABRIC_BTN_Y_OFFSET = 4;
    private static final int FABRIC_BTN_W = 10;
    private static final int FABRIC_BTN_H = 12;
    //?}

    private static final int TAB_WIDTH = 26;
    private static final int TAB_HEIGHT = 32;
    private static final int TAB_SPACING = 27;
    private static final int TOP_SLOTS = 5;
    private static final int GROUPS_PER_PAGE = 10;
    private static final int TABS_PER_GROUP_PAGE = 9;

    private static final int EDIT_BTN_SIZE = 18;

    private static final float CHILD_STAGGER_SEC = 0.025F;
    private static final float CHILD_POP_DURATION_SEC = 0.24F;
    private static final float CLOSE_TAB_STAGGER_SEC = 0.016F;
    private static final float CLOSE_TAB_DURATION_SEC = 0.14F;
    private static final float PAGE_SLIDE_DURATION_SEC = 0.34F;
    private static final float TAB_SELECT_DURATION_SEC = 0.20F;

    // Smooth integrated speed curve for page slides: gentle launch, swift middle glide, long silky settle
    private static final float[] PAGE_SLIDE_SPEED = {
            0.00F, 0.00F,
            0.08F, 0.14F,
            0.18F, 0.52F,
            0.30F, 0.92F,
            0.40F, 1.00F,
            0.52F, 0.84F,
            0.64F, 0.56F,
            0.76F, 0.30F,
            0.88F, 0.11F,
            0.95F, 0.03F,
            1.00F, 0.00F
    };
    private static final float[] PAGE_SLIDE_CURVE = buildSpeedCurve(PAGE_SLIDE_SPEED, 256);

    // Smooth integrated speed curve for tab selection slides: gentle ease-in, silky ease-out, zero bounce
    private static final float[] TAB_SLIDE_SPEED = {
            0.00F, 0.00F,
            0.10F, 0.22F,
            0.22F, 0.72F,
            0.34F, 1.00F,
            0.48F, 0.88F,
            0.62F, 0.58F,
            0.76F, 0.28F,
            0.88F, 0.10F,
            0.96F, 0.02F,
            1.00F, 0.00F
    };
    private static final float[] TAB_SLIDE_CURVE = buildSpeedCurve(TAB_SLIDE_SPEED, 256);

    private static @Nullable CreativeModeTab lastSelectedTab;
    private static @Nullable OpenTransition activeTransition;
    private static @Nullable CloseTransition activeCloseTransition;
    private static @Nullable PageTransition activePageTransition;
    private static @Nullable TabSelectTransition activeTabSelect;

    private record OpenTransition(String groupId, int sourceSlot, int color, ItemStack icon, boolean wasSelected,
                                  long startNanos, float backDurationSec, float totalDurationSec) {
        boolean fromBottom() {
            return sourceSlot >= TOP_SLOTS;
        }

        float elapsedSec() {
            return Math.max(0.0F, (System.nanoTime() - startNanos) / 1_000_000_000.0F);
        }

        float backProgress() {
            return Math.max(0.0F, Math.min(1.0F, elapsedSec() / backDurationSec));
        }

        boolean finished() {
            return elapsedSec() >= totalDurationSec;
        }
    }

    private record ClosingTab(int slot, ItemStack icon, boolean selected) {
    }

    private record CloseTransition(String groupId, int targetSlot, int color, ItemStack icon,
                                   List<ClosingTab> closingTabs, long startNanos,
                                   float backDurationSec, float totalDurationSec) {
        boolean toBottom() {
            return targetSlot >= TOP_SLOTS;
        }

        float elapsedSec() {
            return Math.max(0.0F, (System.nanoTime() - startNanos) / 1_000_000_000.0F);
        }

        float backProgress() {
            return Math.max(0.0F, Math.min(1.0F, elapsedSec() / backDurationSec));
        }

        boolean finished() {
            return elapsedSec() >= totalDurationSec;
        }
    }

    private record PageSlot(int slot, boolean isGroup, int color, ItemStack icon, boolean selected) {
    }

    private record PageTransition(boolean inGroup, @Nullable String groupId, int direction,
                                  List<PageSlot> outgoing, long startNanos, float durationSec) {
        float elapsedSec() {
            return Math.max(0.0F, (System.nanoTime() - startNanos) / 1_000_000_000.0F);
        }

        float progress() {
            return Math.max(0.0F, Math.min(1.0F, elapsedSec() / durationSec));
        }

        boolean finished() {
            return elapsedSec() >= durationSec;
        }
    }

    private record TabSelectTransition(@Nullable CreativeModeTab fromTab, CreativeModeTab toTab,
                                       long startNanos, float durationSec) {
        float progress() {
            float elapsed = Math.max(0.0F, (System.nanoTime() - startNanos) / 1_000_000_000.0F);
            return Math.max(0.0F, Math.min(1.0F, elapsed / durationSec));
        }

        boolean finished() {
            return progress() >= 1.0F;
        }
    }

    private CreativeTabBarController() {
    }

    public static void onScreenInit() {
        TabGroupManager.get().ensureLoaded();
        activeTransition = null;
        activeCloseTransition = null;
        activePageTransition = null;
        activeTabSelect = null;
    }

    public static void onTabSelected(@Nullable CreativeModeTab previousTab, CreativeModeTab newTab) {
        if (!TabGroupManager.get().animationsEnabled()
                || previousTab == null
                || previousTab == newTab
                || activeTransition != null
                || activeCloseTransition != null
                || activePageTransition != null) {
            return;
        }
        activeTabSelect = new TabSelectTransition(previousTab, newTab, System.nanoTime(), TAB_SELECT_DURATION_SEC);
    }

    public static boolean isAnimatingSpecialTab(CreativeModeTab tab) {
        if (!TabGroupManager.isSpecialTab(tab)) {
            return false;
        }
        TabSelectTransition select = activeTabSelect;
        if (select == null || !TabGroupManager.get().animationsEnabled() || select.finished()) {
            return false;
        }
        return tab == select.toTab() || tab == select.fromTab();
    }

    public static int pageCount() {
        TabGroupManager manager = TabGroupManager.get();
        TabGroup openGroup = manager.openGroup();
        if (openGroup == null) {
            int total = manager.groups().size();
            return Math.max(1, (total + GROUPS_PER_PAGE - 1) / GROUPS_PER_PAGE);
        }
        int total = manager.visibleTabsInGroup(openGroup).size();
        return Math.max(1, (total + TABS_PER_GROUP_PAGE - 1) / TABS_PER_GROUP_PAGE);
    }

    public static int currentPage() {
        TabGroupManager manager = TabGroupManager.get();
        int count = pageCount();
        int raw = manager.openGroup() == null ? manager.groupPage() : manager.tabPage();
        return Math.max(0, Math.min(raw, count - 1));
    }

    public static boolean canPrevPage() {
        return currentPage() > 0;
    }

    public static boolean canNextPage() {
        return currentPage() < pageCount() - 1;
    }

    public static void prevPage() {
        if (!canPrevPage()) {
            return;
        }
        switchPage(-1);
    }

    public static void nextPage() {
        if (!canNextPage()) {
            return;
        }
        switchPage(1);
    }

    private static void switchPage(int direction) {
        TabGroupManager manager = TabGroupManager.get();
        TabGroup openGroup = manager.openGroup();
        activeTransition = null;
        activeCloseTransition = null;
        activeTabSelect = null;

        if (manager.animationsEnabled()) {
            List<PageSlot> outgoing = snapshotCurrentPageSlots(manager, openGroup, lastSelectedTab);
            activePageTransition = new PageTransition(
                    openGroup != null,
                    openGroup == null ? null : openGroup.id(),
                    direction,
                    outgoing,
                    System.nanoTime(),
                    PAGE_SLIDE_DURATION_SEC
            );
        } else {
            activePageTransition = null;
        }

        int next = currentPage() + direction;
        if (openGroup == null) {
            manager.setGroupPage(next);
        } else {
            manager.setTabPage(next);
        }
    }

    private static List<PageSlot> snapshotCurrentPageSlots(TabGroupManager manager, @Nullable TabGroup openGroup,
                                                           @Nullable CreativeModeTab selectedTab) {
        List<PageSlot> snapshot = new ArrayList<>();
        if (openGroup == null) {
            List<TabGroup> groups = manager.groups();
            TabGroup activeGroup = (selectedTab == null || TabGroupManager.isSpecialTab(selectedTab))
                    ? null
                    : manager.findGroupContaining(selectedTab);
            int page = clampPage(manager.groupPage(), groups.size(), GROUPS_PER_PAGE);
            int start = page * GROUPS_PER_PAGE;
            int end = Math.min(groups.size(), start + GROUPS_PER_PAGE);
            for (int i = start; i < end; i++) {
                TabGroup group = groups.get(i);
                boolean isSelected = activeGroup != null && activeGroup.id().equals(group.id());
                snapshot.add(new PageSlot(i - start, true, group.color(), group.iconStack().copy(), isSelected));
            }
        } else {
            List<CreativeModeTab> tabs = manager.visibleTabsInGroup(openGroup);
            int page = clampPage(manager.tabPage(), tabs.size(), TABS_PER_GROUP_PAGE);
            int start = page * TABS_PER_GROUP_PAGE;
            int end = Math.min(tabs.size(), start + TABS_PER_GROUP_PAGE);
            for (int i = start; i < end; i++) {
                CreativeModeTab tab = tabs.get(i);
                snapshot.add(new PageSlot(1 + (i - start), false, 0xFFFFFF, tab.getIconItem().copy(), tab == selectedTab));
            }
        }
        return snapshot;
    }

    public static void renderUnselectedTabs(GuiGraphics graphics, int leftPos, int topPos, int imageWidth, int imageHeight,
                                            CreativeModeTab selectedTab) {
        renderTabsPass(graphics, leftPos, topPos, imageWidth, imageHeight, selectedTab, false);
    }

    public static void renderSelectedAndControls(GuiGraphics graphics, int leftPos, int topPos,
                                                 int imageWidth, int imageHeight, CreativeModeTab selectedTab,
                                                 int mouseX, int mouseY) {
        renderTabsPass(graphics, leftPos, topPos, imageWidth, imageHeight, selectedTab, true);
        renderEditButton(graphics, leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY);
        //? if fabric {
        renderFabricPageButtons(graphics, leftPos, topPos, mouseX, mouseY);
        //?}
    }

    //? if forge || neoforge {
    /*public static void renderForgePageLabel(GuiGraphics graphics, Font font, int leftPos, int topPos, int imageWidth) {
        int count = pageCount();
        if (count <= 1) {
            return;
        }
        Component label = Component.literal(String.format("%d / %d", currentPage() + 1, count));
        GuiCompat.drawCenteredString(graphics, font, label, leftPos + imageWidth / 2, topPos - 44, 0xFFFFFFFF);
    }
    *///?}

    public static void renderTooltips(GuiGraphics graphics, Font font, int leftPos, int topPos,
                                      int imageWidth, int imageHeight, int mouseX, int mouseY) {
        // Edit button tooltip (bottom-right, next to Survival Inventory tab)
        int editX = editButtonX(leftPos, imageWidth);
        int editY = editButtonY(topPos, imageHeight);
        if (inRect(mouseX, mouseY, editX, editY, EDIT_BTN_SIZE, EDIT_BTN_SIZE)) {
            GuiCompat.renderTooltip(graphics, font,
                    List.of(Component.translatable("tab_assembler.creative.edit_tabs")), mouseX, mouseY);
            return;
        }

        //? if fabric {
        int count = pageCount();
        if (count > 1) {
            int fx = leftPos + FABRIC_BTN_X_OFFSET;
            int fy = topPos + FABRIC_BTN_Y_OFFSET;
            if (inRect(mouseX, mouseY, fx, fy, FABRIC_BTN_W * 2, FABRIC_BTN_H)) {
                GuiCompat.renderTooltip(graphics, font,
                        List.of(Component.translatable("fabric.gui.creativeTabPage", currentPage() + 1, count)),
                        mouseX, mouseY);
                return;
            }
        }
        //?}

        TabGroupManager manager = TabGroupManager.get();
        TabGroup openGroup = manager.openGroup();
        if (openGroup == null) {
            List<TabGroup> groups = manager.groups();
            int page = clampPage(manager.groupPage(), groups.size(), GROUPS_PER_PAGE);
            int start = page * GROUPS_PER_PAGE;
            int end = Math.min(groups.size(), start + GROUPS_PER_PAGE);
            for (int i = start; i < end; i++) {
                int slot = i - start;
                if (isHoveringSlot(slot, leftPos, topPos, imageHeight, mouseX, mouseY)) {
                    TabGroup group = groups.get(i);
                    int tabCount = manager.visibleTabsInGroup(group).size();
                    Component countLine = tabCount == 1
                            ? Component.translatable("tab_assembler.creative.tab_count_one")
                            : Component.translatable("tab_assembler.creative.tab_count", tabCount);
                    GuiCompat.renderTooltip(graphics, font,
                            List.of(group.displayName(), countLine.copy().withStyle(ChatFormatting.GRAY)),
                            mouseX, mouseY);
                    return;
                }
            }
        } else {
            if (isHoveringSlot(0, leftPos, topPos, imageHeight, mouseX, mouseY)) {
                GuiCompat.renderTooltip(graphics, font,
                        List.of(
                                Component.translatable("tab_assembler.creative.back"),
                                openGroup.displayName().copy().withStyle(ChatFormatting.GRAY)
                        ),
                        mouseX, mouseY);
                return;
            }
            List<CreativeModeTab> tabs = manager.visibleTabsInGroup(openGroup);
            int page = clampPage(manager.tabPage(), tabs.size(), TABS_PER_GROUP_PAGE);
            int start = page * TABS_PER_GROUP_PAGE;
            int end = Math.min(tabs.size(), start + TABS_PER_GROUP_PAGE);
            for (int i = start; i < end; i++) {
                int slot = 1 + (i - start);
                if (isHoveringSlot(slot, leftPos, topPos, imageHeight, mouseX, mouseY)) {
                    GuiCompat.renderTooltip(graphics, font, List.of(tabs.get(i).getDisplayName()), mouseX, mouseY);
                    return;
                }
            }
        }
    }

    public static boolean handleMouseClicked(CreativeModeInventoryScreen screen, int leftPos, int topPos,
                                             int imageWidth, int imageHeight, double mouseX, double mouseY, int button,
                                             Consumer<CreativeModeTab> selectTabAction) {
        if (button != 0) {
            return false;
        }

        // Edit Tabs button (bottom-right, next to Survival Inventory tab)
        if (inRect(mouseX, mouseY, editButtonX(leftPos, imageWidth), editButtonY(topPos, imageHeight), EDIT_BTN_SIZE, EDIT_BTN_SIZE)) {
            playClick();
            Minecraft.getInstance().setScreen(new TabEditorScreen(screen));
            return true;
        }

        //? if fabric {
        if (pageCount() > 1) {
            int fx = leftPos + FABRIC_BTN_X_OFFSET;
            int fy = topPos + FABRIC_BTN_Y_OFFSET;
            if (inRect(mouseX, mouseY, fx, fy, FABRIC_BTN_W, FABRIC_BTN_H)) {
                if (canPrevPage()) {
                    playClick();
                    prevPage();
                }
                return true;
            }
            if (inRect(mouseX, mouseY, fx + FABRIC_BTN_W, fy, FABRIC_BTN_W, FABRIC_BTN_H)) {
                if (canNextPage()) {
                    playClick();
                    nextPage();
                }
                return true;
            }
        }
        //?}

        TabGroupManager manager = TabGroupManager.get();
        TabGroup openGroup = manager.openGroup();
        if (openGroup == null) {
            List<TabGroup> groups = manager.groups();
            int page = clampPage(manager.groupPage(), groups.size(), GROUPS_PER_PAGE);
            int start = page * GROUPS_PER_PAGE;
            int end = Math.min(groups.size(), start + GROUPS_PER_PAGE);
            for (int i = start; i < end; i++) {
                int slot = i - start;
                if (isHoveringSlot(slot, leftPos, topPos, imageHeight, mouseX, mouseY)) {
                    TabGroup clicked = groups.get(i);
                    playClick();
                    activeCloseTransition = null;
                    activePageTransition = null;
                    activeTabSelect = null;
                    if (manager.animationsEnabled()) {
                        TabGroup activeGroup = (lastSelectedTab == null || TabGroupManager.isSpecialTab(lastSelectedTab))
                                ? null
                                : manager.findGroupContaining(lastSelectedTab);
                        boolean wasSelected = activeGroup != null && activeGroup.id().equals(clicked.id());
                        int childCount = Math.min(TABS_PER_GROUP_PAGE, manager.visibleTabsInGroup(clicked).size());
                        boolean fromBottom = slot >= TOP_SLOTS;
                        float backDur = fromBottom ? 0.36F : (slot == 0 ? 0.22F : 0.28F);
                        float childBaseDelay = fromBottom ? 0.17F : 0.06F;
                        float childEnd = childCount > 0
                                ? childBaseDelay + (childCount - 1) * CHILD_STAGGER_SEC + CHILD_POP_DURATION_SEC
                                : backDur;
                        float totalDur = Math.max(backDur, childEnd);
                        activeTransition = new OpenTransition(
                                clicked.id(),
                                slot,
                                clicked.color(),
                                clicked.iconStack(),
                                wasSelected,
                                System.nanoTime(),
                                backDur,
                                totalDur
                        );
                    } else {
                        activeTransition = null;
                    }
                    manager.openGroup(clicked);
                    CreativeModeTab preferred = manager.preferredTabForGroup(clicked);
                    if (preferred != null) {
                        selectTabAction.accept(preferred);
                    }
                    return true;
                }
            }
        } else {
            if (isHoveringSlot(0, leftPos, topPos, imageHeight, mouseX, mouseY)) {
                playClick();
                activeTransition = null;
                activePageTransition = null;
                activeTabSelect = null;
                if (manager.animationsEnabled()) {
                    List<CreativeModeTab> visibleTabs = manager.visibleTabsInGroup(openGroup);
                    int tPage = clampPage(manager.tabPage(), visibleTabs.size(), TABS_PER_GROUP_PAGE);
                    int tStart = tPage * TABS_PER_GROUP_PAGE;
                    int tEnd = Math.min(visibleTabs.size(), tStart + TABS_PER_GROUP_PAGE);
                    List<ClosingTab> closingTabs = new ArrayList<>(tEnd - tStart);
                    for (int i = tStart; i < tEnd; i++) {
                        CreativeModeTab tab = visibleTabs.get(i);
                        closingTabs.add(new ClosingTab(1 + (i - tStart), tab.getIconItem().copy(), tab == lastSelectedTab));
                    }

                    List<TabGroup> groups = manager.groups();
                    int groupIdx = -1;
                    for (int i = 0; i < groups.size(); i++) {
                        if (groups.get(i).id().equals(openGroup.id())) {
                            groupIdx = i;
                            break;
                        }
                    }
                    int targetSlot = -1;
                    int gPage = clampPage(manager.groupPage(), groups.size(), GROUPS_PER_PAGE);
                    if (groupIdx >= 0) {
                        gPage = groupIdx / GROUPS_PER_PAGE;
                        manager.setGroupPage(gPage);
                        targetSlot = groupIdx % GROUPS_PER_PAGE;
                    }
                    int pageGroupCount = Math.max(0, Math.min(GROUPS_PER_PAGE, groups.size() - gPage * GROUPS_PER_PAGE));
                    int otherGroupCount = Math.max(0, pageGroupCount - (targetSlot >= 0 ? 1 : 0));

                    boolean toBottom = targetSlot >= TOP_SLOTS;
                    float backDur = toBottom ? 0.36F : (targetSlot <= 0 ? 0.22F : 0.28F);
                    float groupBaseDelay = toBottom ? 0.14F : 0.06F;
                    float groupsEnd = otherGroupCount > 0
                            ? groupBaseDelay + (otherGroupCount - 1) * CHILD_STAGGER_SEC + CHILD_POP_DURATION_SEC
                            : backDur;
                    float closeEnd = closingTabs.isEmpty()
                            ? 0.0F
                            : (closingTabs.size() - 1) * CLOSE_TAB_STAGGER_SEC + CLOSE_TAB_DURATION_SEC;
                    float totalDur = Math.max(backDur, Math.max(groupsEnd, closeEnd));

                    activeCloseTransition = new CloseTransition(
                            openGroup.id(),
                            targetSlot,
                            openGroup.color(),
                            openGroup.iconStack(),
                            closingTabs,
                            System.nanoTime(),
                            backDur,
                            totalDur
                    );
                } else {
                    activeCloseTransition = null;
                }
                manager.closeGroup();
                return true;
            }

            List<CreativeModeTab> tabs = manager.visibleTabsInGroup(openGroup);
            int page = clampPage(manager.tabPage(), tabs.size(), TABS_PER_GROUP_PAGE);
            int start = page * TABS_PER_GROUP_PAGE;
            int end = Math.min(tabs.size(), start + TABS_PER_GROUP_PAGE);
            for (int i = start; i < end; i++) {
                int slot = 1 + (i - start);
                if (isHoveringSlot(slot, leftPos, topPos, imageHeight, mouseX, mouseY)) {
                    CreativeModeTab tab = tabs.get(i);
                    playClick();
                    activeTransition = null;
                    activeCloseTransition = null;
                    activePageTransition = null;
                    manager.rememberSelectedTab(tab);
                    selectTabAction.accept(tab);
                    return true;
                }
            }
        }

        return false;
    }

    public static boolean isMouseOverCustomUi(int leftPos, int topPos, int imageWidth, int imageHeight,
                                              double mouseX, double mouseY) {
        if (inRect(mouseX, mouseY, editButtonX(leftPos, imageWidth), editButtonY(topPos, imageHeight), EDIT_BTN_SIZE, EDIT_BTN_SIZE)) {
            return true;
        }
        if (pageCount() > 1) {
            //? if fabric {
            int fx = leftPos + FABRIC_BTN_X_OFFSET;
            int fy = topPos + FABRIC_BTN_Y_OFFSET;
            if (inRect(mouseX, mouseY, fx, fy, FABRIC_BTN_W * 2, FABRIC_BTN_H)) {
                return true;
            }
            //?} else {
            /*if (inRect(mouseX, mouseY, leftPos, topPos - 50, 20, 20)
                    || inRect(mouseX, mouseY, leftPos + imageWidth - 20, topPos - 50, 20, 20)) {
                return true;
            }
            *///?}
        }
        for (int slot = 0; slot < GROUPS_PER_PAGE; slot++) {
            if (isHoveringSlot(slot, leftPos, topPos, imageHeight, mouseX, mouseY)) {
                return true;
            }
        }
        return false;
    }

    //? if fabric {
    private static void renderFabricPageButtons(GuiGraphics graphics, int leftPos, int topPos, int mouseX, int mouseY) {
        if (pageCount() <= 1) {
            return;
        }
        int fx = leftPos + FABRIC_BTN_X_OFFSET;
        int fy = topPos + FABRIC_BTN_Y_OFFSET;
        drawFabricPageButton(graphics, fx, fy, false, canPrevPage(),
                inRect(mouseX, mouseY, fx, fy, FABRIC_BTN_W, FABRIC_BTN_H));
        drawFabricPageButton(graphics, fx + FABRIC_BTN_W, fy, true, canNextPage(),
                inRect(mouseX, mouseY, fx + FABRIC_BTN_W, fy, FABRIC_BTN_W, FABRIC_BTN_H));
    }

    private static void drawFabricPageButton(GuiGraphics graphics, int x, int y, boolean isNext,
                                             boolean active, boolean hovered) {
        int u = (active && hovered ? 20 : 0) + (isNext ? 10 : 0);
        int v = active ? 0 : 12;
        GuiCompat.blitRegion(graphics, TEX_FABRIC_BUTTONS, x, y, u, v, FABRIC_BTN_W, FABRIC_BTN_H, 256, 256);
    }
    //?}

    private static void renderTabsPass(GuiGraphics graphics, int leftPos, int topPos, int imageWidth, int imageHeight,
                                       CreativeModeTab selectedTab, boolean selectedPass) {
        lastSelectedTab = selectedTab;
        TabGroupManager manager = TabGroupManager.get();
        TabGroup openGroup = manager.openGroup();

        // Check active horizontal page-slide transition
        PageTransition pageTrans = activePageTransition;
        if (pageTrans != null) {
            boolean matchesContext = (openGroup == null && !pageTrans.inGroup())
                    || (openGroup != null && pageTrans.inGroup() && openGroup.id().equals(pageTrans.groupId()));
            if (!manager.animationsEnabled() || !matchesContext || pageTrans.finished()) {
                activePageTransition = null;
                pageTrans = null;
            }
        }
        if (pageTrans != null) {
            List<PageSlot> incoming = snapshotCurrentPageSlots(manager, openGroup, selectedTab);
            renderPageAnimation(graphics, leftPos, topPos, imageHeight, openGroup, pageTrans, incoming, selectedPass);
            return;
        }

        TabSelectTransition tabSelect = activeTabSelect;
        if (tabSelect != null && (!manager.animationsEnabled() || tabSelect.finished())) {
            activeTabSelect = null;
            tabSelect = null;
        }

        if (openGroup == null) {
            activeTransition = null;
            List<TabGroup> groups = manager.groups();
            int page = clampPage(manager.groupPage(), groups.size(), GROUPS_PER_PAGE);
            manager.setGroupPage(page);
            int start = page * GROUPS_PER_PAGE;
            int end = Math.min(groups.size(), start + GROUPS_PER_PAGE);

            TabGroup activeGroup = TabGroupManager.isSpecialTab(selectedTab)
                    ? null
                    : manager.findGroupContaining(selectedTab);
            TabGroup prevGroup = (tabSelect != null && tabSelect.fromTab() != null && !TabGroupManager.isSpecialTab(tabSelect.fromTab()))
                    ? manager.findGroupContaining(tabSelect.fromTab())
                    : null;

            CloseTransition close = activeCloseTransition;
            if (close != null && (!manager.animationsEnabled() || close.finished())) {
                activeCloseTransition = null;
                close = null;
            }
            if (close != null) {
                renderClosingAnimation(graphics, leftPos, topPos, imageWidth, imageHeight,
                        close, groups, start, end, activeGroup, selectedPass);
                return;
            }

            for (int i = start; i < end; i++) {
                TabGroup group = groups.get(i);
                int slot = i - start;
                boolean isSelected = activeGroup != null && activeGroup.id().equals(group.id());
                boolean isDeselecting = tabSelect != null && !isSelected && prevGroup != null
                        && prevGroup.id().equals(group.id());
                if (isDeselecting) {
                    drawAnimatedGroupTab(graphics, slot, leftPos, topPos, imageWidth, imageHeight,
                            group, tabSelect.progress(), false, selectedPass);
                    continue;
                }
                if (isSelected != selectedPass) {
                    continue;
                }
                drawGroupTab(graphics, slot, leftPos, topPos, imageHeight, group, isSelected);
            }
            if (tabSelect != null) {
                renderAnimatingSpecialTabs(graphics, leftPos, topPos, imageWidth, imageHeight, tabSelect, selectedPass);
            }
            return;
        }

        activeCloseTransition = null;

        // Check active open-group transition
        OpenTransition transition = activeTransition;
        if (transition != null && (!manager.animationsEnabled() || !transition.groupId().equals(openGroup.id()) || transition.finished())) {
            activeTransition = null;
            transition = null;
        }

        List<CreativeModeTab> tabs = manager.visibleTabsInGroup(openGroup);
        int page = clampPage(manager.tabPage(), tabs.size(), TABS_PER_GROUP_PAGE);
        manager.setTabPage(page);
        int start = page * TABS_PER_GROUP_PAGE;
        int end = Math.min(tabs.size(), start + TABS_PER_GROUP_PAGE);

        if (transition != null) {
            renderOpeningAnimation(graphics, leftPos, topPos, imageWidth, imageHeight,
                    transition, tabs, start, end, selectedTab, selectedPass);
            return;
        }

        if (!selectedPass) {
            drawBackTab(graphics, leftPos, topPos, openGroup);
        }

        for (int i = start; i < end; i++) {
            CreativeModeTab tab = tabs.get(i);
            int slot = 1 + (i - start);
            boolean isSelected = tab == selectedTab;
            boolean isSelecting = tabSelect != null && tab == tabSelect.toTab() && isSelected;
            boolean isDeselecting = tabSelect != null && tab == tabSelect.fromTab() && !isSelected;
            if (isSelecting || isDeselecting) {
                boolean isTop = slot < TOP_SLOTS;
                int col = slot % TOP_SLOTS;
                int x = slotX(slot, leftPos);
                int y = slotY(slot, topPos, imageHeight);
                drawAnimatedVanillaTab(graphics, isTop, col, x, y, leftPos, topPos, imageWidth, imageHeight,
                        tab.getIconItem(), tabSelect.progress(), isSelecting, selectedPass);
                continue;
            }
            if (isSelected != selectedPass) {
                continue;
            }
            drawVanillaChildTab(graphics, slot, leftPos, topPos, imageHeight, tab, isSelected);
        }

        if (tabSelect != null) {
            renderAnimatingSpecialTabs(graphics, leftPos, topPos, imageWidth, imageHeight, tabSelect, selectedPass);
        }
    }

    private static void renderPageAnimation(GuiGraphics graphics, int leftPos, int topPos, int imageHeight,
                                            @Nullable TabGroup openGroup, PageTransition transition,
                                            List<PageSlot> incoming, boolean selectedPass) {
        if (transition.inGroup() && openGroup != null && !selectedPass) {
            drawBackTab(graphics, leftPos, topPos, openGroup);
        }

        float slide = samplePageSlideCurve(transition.progress());
        int topTravel = (transition.inGroup() ? (TOP_SLOTS - 1) : TOP_SLOTS) * TAB_SPACING;
        int bottomTravel = TOP_SLOTS * TAB_SPACING;
        int topOutOffsetX = Math.round(-transition.direction() * topTravel * slide);
        int topInOffsetX = Math.round(transition.direction() * topTravel * (1.0F - slide));
        int bottomOutOffsetX = Math.round(-transition.direction() * bottomTravel * slide);
        int bottomInOffsetX = Math.round(transition.direction() * bottomTravel * (1.0F - slide));

        int topClipLeft = transition.inGroup() ? slotX(1, leftPos) : leftPos;
        int clipRight = leftPos + TOP_SLOTS * TAB_SPACING;
        int bottomClipLeft = leftPos;

        // Top row outgoing & incoming
        graphics.enableScissor(topClipLeft, topPos - 36, clipRight, topPos + 4);
        drawPageRow(graphics, transition.outgoing(), true, topOutOffsetX, leftPos, topPos, imageHeight, selectedPass);
        drawPageRow(graphics, incoming, true, topInOffsetX, leftPos, topPos, imageHeight, selectedPass);
        graphics.disableScissor();

        // Bottom row outgoing & incoming
        graphics.enableScissor(bottomClipLeft, topPos + imageHeight - 4, clipRight, topPos + imageHeight + 36);
        drawPageRow(graphics, transition.outgoing(), false, bottomOutOffsetX, leftPos, topPos, imageHeight, selectedPass);
        drawPageRow(graphics, incoming, false, bottomInOffsetX, leftPos, topPos, imageHeight, selectedPass);
        graphics.disableScissor();
    }

    private static void drawPageRow(GuiGraphics graphics, List<PageSlot> slots, boolean topRow, int offsetX,
                                    int leftPos, int topPos, int imageHeight, boolean selectedPass) {
        for (PageSlot ps : slots) {
            boolean isTop = ps.slot() < TOP_SLOTS;
            if (isTop != topRow || ps.selected() != selectedPass) {
                continue;
            }
            int x = slotX(ps.slot(), leftPos) + offsetX;
            int y = slotY(ps.slot(), topPos, imageHeight);
            int iconY = isTop ? (y + 8) : (y + 6);
            if (ps.isGroup()) {
                blitGroupTabBackground(graphics, isTop, ps.selected(), ps.slot() % TOP_SLOTS, x, y,
                        TabGroup.clampedTabColor(ps.color()), 1.0F);
            } else {
                GuiCompat.blitVanillaTab(graphics, isTop, ps.selected(), ps.slot() % TOP_SLOTS, x, y);
            }
            GuiCompat.renderItem(graphics, ps.icon(), x + 5, iconY);
        }
    }

    private static void renderOpeningAnimation(GuiGraphics graphics, int leftPos, int topPos,
                                               int imageWidth, int imageHeight, OpenTransition transition,
                                               List<CreativeModeTab> tabs, int start, int end,
                                               CreativeModeTab selectedTab, boolean selectedPass) {
        float elapsed = transition.elapsedSec();
        float t = transition.backProgress();
        int clampedColor = TabGroup.clampedTabColor(transition.color());

        // 1. Emerging child tabs: render selected tab in selectedPass with smooth seam reveal so there is no cut
        float childBaseDelay = transition.fromBottom() ? 0.17F : 0.06F;
        for (int i = start; i < end; i++) {
            CreativeModeTab tab = tabs.get(i);
            boolean isSelected = tab == selectedTab;
            if (isSelected != selectedPass) {
                continue;
            }
            int k = i - start;
            float tabElapsed = elapsed - (childBaseDelay + k * CHILD_STAGGER_SEC);
            if (tabElapsed <= 0.0F) {
                continue;
            }
            float raw = Math.min(1.0F, tabElapsed / CHILD_POP_DURATION_SEC);
            float popCurve = easeOutBack(raw, 1.15F);
            float smooth = easeOutCubic(raw);
            int slot = 1 + k;
            boolean isTop = slot < TOP_SLOTS;
            int col = slot % TOP_SLOTS;
            int drawX = slotX(slot, leftPos) + Math.round((1.0F - smooth) * -5.0F);
            float iconScale = 0.78F + 0.22F * smooth;
            int seam = isSelected
                    ? Math.round(4.0F * easeInOutCubic(Math.max(0.0F, (raw - 0.45F) / 0.55F)))
                    : Math.round(4.0F * smooth);

            if (isTop) {
                int drawY = Math.round(topPos - 28.0F * popCurve);
                graphics.enableScissor(leftPos - 10, topPos - 36, leftPos + imageWidth + 10, topPos + seam);
                GuiCompat.blitVanillaTab(graphics, true, isSelected, col, drawX, drawY);
                GuiCompat.renderItemScaled(graphics, tab.getIconItem(), drawX + 5, drawY + 8, iconScale);
                graphics.disableScissor();
            } else {
                int drawY = Math.round((topPos + imageHeight - 32.0F) + 28.0F * popCurve);
                graphics.enableScissor(leftPos - 10, topPos + imageHeight - seam, leftPos + imageWidth + 10, topPos + imageHeight + 36);
                GuiCompat.blitVanillaTab(graphics, false, isSelected, col, drawX, drawY);
                GuiCompat.renderItemScaled(graphics, tab.getIconItem(), drawX + 5, drawY + 6, iconScale);
                graphics.disableScissor();
            }
        }

        // 2. Animated group -> back tab (anticipates selected state & rounded corners seamlessly)
        if (!transition.fromBottom()) {
            float slideT = easeInOutCubic(t);
            int startX = slotX(transition.sourceSlot(), leftPos);
            int endX = slotX(0, leftPos);
            int x = Math.round(startX + (endX - startX) * slideT);
            int arcY = transition.sourceSlot() == 0 ? 0 : Math.round((float) Math.sin(t * Math.PI) * 3.0F);
            int y = topPos - 28 + arcY;
            boolean fadingFromSelected = transition.wasSelected() && t < 0.35F;
            int col = t < 0.5F ? (transition.sourceSlot() % TOP_SLOTS) : 0;

            if (!selectedPass) {
                blitGroupTabBackground(graphics, true, false, col, x, y, clampedColor, 1.0F);
                if (!fadingFromSelected) {
                    if (t < 0.45F) {
                        float iconScale = 1.0F - easeInCubic(t / 0.45F);
                        GuiCompat.renderItemScaled(graphics, transition.icon(), x + 5, y + 8, iconScale);
                    } else {
                        float arrowAlpha = easeOutCubic((t - 0.45F) / 0.55F);
                        GuiCompat.blitTextureAlpha(graphics, TEX_BACK_ARROW, x + 5, y + 8, 16, 16, arrowAlpha);
                    }
                }
            } else if (fadingFromSelected) {
                float selAlpha = 1.0F - easeInOutCubic(t / 0.35F);
                graphics.enableScissor(leftPos - 10, topPos - 36, leftPos + imageWidth + 10, topPos + 4);
                blitGroupTabBackground(graphics, true, true, col, x, y, clampedColor, selAlpha);
                float iconScale = 1.0F - easeInCubic(t / 0.45F);
                GuiCompat.renderItemScaled(graphics, transition.icon(), x + 5, y + 8, iconScale);
                graphics.disableScissor();
            }
        } else {
            float split = 0.45F;
            if (t < split) {
                boolean drawInSelectedPass = transition.wasSelected();
                if (selectedPass != drawInSelectedPass) {
                    return;
                }
                float phaseT = t / split;
                float p = easeInCubic(phaseT);
                int x = slotX(transition.sourceSlot(), leftPos);
                int y = Math.round((topPos + imageHeight - 4.0F) - 28.0F * p);
                float iconScale = 1.0F - easeInQuad(phaseT);
                int seam = drawInSelectedPass
                        ? Math.round(4.0F * (1.0F - easeInOutCubic(Math.min(1.0F, phaseT / 0.45F))))
                        : Math.round(4.0F * (1.0F - p));
                int col = transition.sourceSlot() % TOP_SLOTS;

                graphics.enableScissor(leftPos - 10, topPos + imageHeight - seam, leftPos + imageWidth + 10, topPos + imageHeight + 36);
                blitGroupTabBackground(graphics, false, drawInSelectedPass, col, x, y, clampedColor, 1.0F);
                GuiCompat.renderItemScaled(graphics, transition.icon(), x + 5, y + 6, iconScale);
                graphics.disableScissor();
            } else if (!selectedPass) {
                float raw = (t - split) / (1.0F - split);
                float popCurve = easeOutBack(raw, 1.25F);
                float fade = easeOutCubic(raw);
                int x = slotX(0, leftPos);
                int y = Math.round(topPos - 28.0F * popCurve);
                int seam = Math.round(4.0F * fade);

                graphics.enableScissor(leftPos - 10, topPos - 36, leftPos + imageWidth + 10, topPos + seam);
                blitGroupTabBackground(graphics, true, false, 0, x, y, clampedColor, 1.0F);
                GuiCompat.blitTextureAlpha(graphics, TEX_BACK_ARROW, x + 5, y + 8, 16, 16, fade);
                graphics.disableScissor();
            }
        }
    }

    private static void renderClosingAnimation(GuiGraphics graphics, int leftPos, int topPos,
                                               int imageWidth, int imageHeight, CloseTransition transition,
                                               List<TabGroup> groups, int start, int end,
                                               @Nullable TabGroup activeGroup, boolean selectedPass) {
        float elapsed = transition.elapsedSec();
        float t = transition.backProgress();
        int clampedColor = TabGroup.clampedTabColor(transition.color());

        // 1. Retracting child tabs: selected tab retracts from its selected state in selectedPass with zero start cut
        List<ClosingTab> closingTabs = transition.closingTabs();
        int closingCount = closingTabs.size();
        for (int idx = 0; idx < closingCount; idx++) {
            ClosingTab ct = closingTabs.get(idx);
            if (ct.selected() != selectedPass) {
                continue;
            }
            int reverseOrder = closingCount - 1 - idx;
            float delay = reverseOrder * CLOSE_TAB_STAGGER_SEC;
            float tabElapsed = elapsed - delay;
            if (tabElapsed >= CLOSE_TAB_DURATION_SEC) {
                continue;
            }
            float raw = Math.max(0.0F, tabElapsed / CLOSE_TAB_DURATION_SEC);
            float p = easeInCubic(raw);
            int slot = ct.slot();
            boolean isTop = slot < TOP_SLOTS;
            int col = slot % TOP_SLOTS;
            int drawX = slotX(slot, leftPos) + Math.round(p * -4.0F);
            float iconScale = 1.0F - 0.25F * p;
            int seam = ct.selected()
                    ? Math.round(4.0F * (1.0F - easeInOutCubic(Math.min(1.0F, raw / 0.40F))))
                    : Math.round(4.0F * (1.0F - p));

            if (isTop) {
                int drawY = Math.round((topPos - 28.0F) + 28.0F * p);
                graphics.enableScissor(leftPos - 10, topPos - 36, leftPos + imageWidth + 10, topPos + seam);
                GuiCompat.blitVanillaTab(graphics, true, ct.selected(), col, drawX, drawY);
                GuiCompat.renderItemScaled(graphics, ct.icon(), drawX + 5, drawY + 8, iconScale);
                graphics.disableScissor();
            } else {
                int drawY = Math.round((topPos + imageHeight - 4.0F) - 28.0F * p);
                graphics.enableScissor(leftPos - 10, topPos + imageHeight - seam, leftPos + imageWidth + 10, topPos + imageHeight + 36);
                GuiCompat.blitVanillaTab(graphics, false, ct.selected(), col, drawX, drawY);
                GuiCompat.renderItemScaled(graphics, ct.icon(), drawX + 5, drawY + 6, iconScale);
                graphics.disableScissor();
            }
        }

        // 2. Other group tabs emerge with smooth seam reveal & selected state anticipation
        float groupBaseDelay = transition.toBottom() ? 0.14F : 0.06F;
        int order = 0;
        for (int i = start; i < end; i++) {
            int slot = i - start;
            if (slot == transition.targetSlot()) {
                continue;
            }
            float tabElapsed = elapsed - (groupBaseDelay + order * CHILD_STAGGER_SEC);
            order++;
            TabGroup group = groups.get(i);
            boolean isSelected = activeGroup != null && activeGroup.id().equals(group.id());
            if (isSelected != selectedPass || tabElapsed <= 0.0F) {
                continue;
            }
            float raw = Math.min(1.0F, tabElapsed / CHILD_POP_DURATION_SEC);
            float popCurve = easeOutBack(raw, 1.15F);
            float smooth = easeOutCubic(raw);
            boolean isTop = slot < TOP_SLOTS;
            int drawX = slotX(slot, leftPos) + Math.round((1.0F - smooth) * -5.0F);
            float iconScale = 0.78F + 0.22F * smooth;
            int color = TabGroup.clampedTabColor(group.color());
            int seam = isSelected
                    ? Math.round(4.0F * easeInOutCubic(Math.max(0.0F, (raw - 0.45F) / 0.55F)))
                    : Math.round(4.0F * smooth);

            if (isTop) {
                int drawY = Math.round(topPos - 28.0F * popCurve);
                graphics.enableScissor(leftPos - 10, topPos - 36, leftPos + imageWidth + 10, topPos + seam);
                blitGroupTabBackground(graphics, true, isSelected, slot % TOP_SLOTS, drawX, drawY, color, 1.0F);
                GuiCompat.renderItemScaled(graphics, group.iconStack(), drawX + 5, drawY + 8, iconScale);
                graphics.disableScissor();
            } else {
                int drawY = Math.round((topPos + imageHeight - 32.0F) + 28.0F * popCurve);
                graphics.enableScissor(leftPos - 10, topPos + imageHeight - seam, leftPos + imageWidth + 10, topPos + imageHeight + 36);
                blitGroupTabBackground(graphics, false, isSelected, slot % TOP_SLOTS, drawX, drawY, color, 1.0F);
                GuiCompat.renderItemScaled(graphics, group.iconStack(), drawX + 5, drawY + 6, iconScale);
                graphics.disableScissor();
            }
        }

        // 3. Returning back tab -> group tab morphing & smoothly blending into selected state if active
        boolean willBeSelected = activeGroup != null && activeGroup.id().equals(transition.groupId());
        if (transition.targetSlot() < 0) {
            if (!selectedPass) {
                float p = easeInCubic(t);
                int x = slotX(0, leftPos);
                int y = Math.round((topPos - 28.0F) + 28.0F * p);
                float arrowAlpha = 1.0F - easeInQuad(t);
                int seam = Math.round(4.0F * (1.0F - p));
                graphics.enableScissor(leftPos - 10, topPos - 36, leftPos + imageWidth + 10, topPos + seam);
                blitGroupTabBackground(graphics, true, false, 0, x, y, clampedColor, 1.0F);
                GuiCompat.blitTextureAlpha(graphics, TEX_BACK_ARROW, x + 5, y + 8, 16, 16, arrowAlpha);
                graphics.disableScissor();
            }
        } else if (!transition.toBottom()) {
            float slideT = easeInOutCubic(t);
            int startX = slotX(0, leftPos);
            int endX = slotX(transition.targetSlot(), leftPos);
            int x = Math.round(startX + (endX - startX) * slideT);
            int arcY = transition.targetSlot() == 0 ? 0 : Math.round((float) Math.sin(t * Math.PI) * 3.0F);
            int y = topPos - 28 + arcY;
            boolean blendingToSelected = willBeSelected && t > 0.55F;
            int col = t < 0.5F ? 0 : (transition.targetSlot() % TOP_SLOTS);

            if (!selectedPass) {
                blitGroupTabBackground(graphics, true, false, col, x, y, clampedColor, 1.0F);
                if (!blendingToSelected) {
                    if (t < 0.45F) {
                        float arrowAlpha = 1.0F - easeInCubic(t / 0.45F);
                        GuiCompat.blitTextureAlpha(graphics, TEX_BACK_ARROW, x + 5, y + 8, 16, 16, arrowAlpha);
                    } else {
                        float iconScale = easeOutCubic((t - 0.45F) / 0.55F);
                        GuiCompat.renderItemScaled(graphics, transition.icon(), x + 5, y + 8, iconScale);
                    }
                }
            } else if (blendingToSelected) {
                float selAlpha = easeInOutCubic((t - 0.55F) / 0.45F);
                graphics.enableScissor(leftPos - 10, topPos - 36, leftPos + imageWidth + 10, topPos + 4);
                blitGroupTabBackground(graphics, true, true, col, x, y, clampedColor, selAlpha);
                float iconScale = easeOutCubic((t - 0.45F) / 0.55F);
                GuiCompat.renderItemScaled(graphics, transition.icon(), x + 5, y + 8, iconScale);
                graphics.disableScissor();
            }
        } else {
            float split = 0.45F;
            if (t < split) {
                if (!selectedPass) {
                    float p = easeInCubic(t / split);
                    int x = slotX(0, leftPos);
                    int y = Math.round((topPos - 28.0F) + 28.0F * p);
                    float arrowAlpha = 1.0F - easeInQuad(t / split);
                    int seam = Math.round(4.0F * (1.0F - p));

                    graphics.enableScissor(leftPos - 10, topPos - 36, leftPos + imageWidth + 10, topPos + seam);
                    blitGroupTabBackground(graphics, true, false, 0, x, y, clampedColor, 1.0F);
                    GuiCompat.blitTextureAlpha(graphics, TEX_BACK_ARROW, x + 5, y + 8, 16, 16, arrowAlpha);
                    graphics.disableScissor();
                }
            } else if (selectedPass == willBeSelected) {
                float raw = (t - split) / (1.0F - split);
                float popCurve = easeOutBack(raw, 1.25F);
                float smooth = easeOutCubic(raw);
                float iconScale = 0.2F + 0.8F * smooth;
                int x = slotX(transition.targetSlot(), leftPos);
                int y = Math.round((topPos + imageHeight - 32.0F) + 28.0F * popCurve);
                int seam = willBeSelected
                        ? Math.round(4.0F * easeInOutCubic(Math.max(0.0F, (raw - 0.45F) / 0.55F)))
                        : Math.round(4.0F * smooth);
                int col = transition.targetSlot() % TOP_SLOTS;

                graphics.enableScissor(leftPos - 10, topPos + imageHeight - seam, leftPos + imageWidth + 10, topPos + imageHeight + 36);
                blitGroupTabBackground(graphics, false, willBeSelected, col, x, y, clampedColor, 1.0F);
                GuiCompat.renderItemScaled(graphics, transition.icon(), x + 5, y + 6, iconScale);
                graphics.disableScissor();
            }
        }
    }

    private static void blitGroupTabBackground(GuiGraphics graphics, boolean isTop, boolean isSelected,
                                               int column, int x, int y, int clampedColor, float alpha) {
        if (TabGroupManager.get().soberTabsEnabled()) {
            GuiCompat.blitVanillaTabTintedAlpha(graphics, isTop, isSelected, column, x, y, clampedColor, alpha);
            return;
        }
        ResourceLocation tex = isTop
                ? (isSelected ? TEX_GROUP_TOP_SELECTED : TEX_GROUP_TOP_UNSELECTED)
                : (isSelected ? TEX_GROUP_BOTTOM_SELECTED : TEX_GROUP_BOTTOM_UNSELECTED);
        GuiCompat.blitTintedTextureAlpha(graphics, tex, x, y, TAB_WIDTH, TAB_HEIGHT, clampedColor, alpha);
    }

    private static void drawGroupTab(GuiGraphics graphics, int slot, int leftPos, int topPos, int imageHeight,
                                     TabGroup group, boolean isSelected) {
        boolean isTop = slot < TOP_SLOTS;
        int x = slotX(slot, leftPos);
        int y = slotY(slot, topPos, imageHeight);
        blitGroupTabBackground(graphics, isTop, isSelected, slot % TOP_SLOTS, x, y,
                TabGroup.clampedTabColor(group.color()), 1.0F);
        int iconY = isTop ? (y + 8) : (y + 6);
        GuiCompat.renderItem(graphics, group.iconStack(), x + 5, iconY);
    }

    private static void drawBackTab(GuiGraphics graphics, int leftPos, int topPos, TabGroup openGroup) {
        int x = slotX(0, leftPos);
        int y = topPos - 28;
        blitGroupTabBackground(graphics, true, false, 0, x, y,
                TabGroup.clampedTabColor(openGroup.color()), 1.0F);
        GuiCompat.blitTexture(graphics, TEX_BACK_ARROW, x + 5, y + 8, 16, 16);
    }

    private static void drawVanillaChildTab(GuiGraphics graphics, int slot, int leftPos, int topPos, int imageHeight,
                                            CreativeModeTab tab, boolean isSelected) {
        boolean isTop = slot < TOP_SLOTS;
        int col = slot % TOP_SLOTS;
        int x = slotX(slot, leftPos);
        int y = slotY(slot, topPos, imageHeight);
        GuiCompat.blitVanillaTab(graphics, isTop, isSelected, col, x, y);
        int iconY = isTop ? (y + 8) : (y + 6);
        GuiCompat.renderItem(graphics, tab.getIconItem(), x + 5, iconY);
    }

    private static void renderAnimatingSpecialTabs(GuiGraphics graphics, int leftPos, int topPos,
                                                   int imageWidth, int imageHeight,
                                                   TabSelectTransition transition, boolean selectedPass) {
        CreativeModeTab from = transition.fromTab();
        if (from != null && TabGroupManager.isSpecialTab(from)) {
            drawAnimatingSpecialTab(graphics, from, leftPos, topPos, imageWidth, imageHeight,
                    transition.progress(), false, selectedPass);
        }
        CreativeModeTab to = transition.toTab();
        if (TabGroupManager.isSpecialTab(to)) {
            drawAnimatingSpecialTab(graphics, to, leftPos, topPos, imageWidth, imageHeight,
                    transition.progress(), true, selectedPass);
        }
    }

    private static void drawAnimatingSpecialTab(GuiGraphics graphics, CreativeModeTab tab, int leftPos, int topPos,
                                                int imageWidth, int imageHeight, float progress,
                                                boolean becomingSelected, boolean selectedPass) {
        boolean isTop = tab.row() == CreativeModeTab.Row.TOP;
        int col = tab.column();
        int relX = tab.isAlignedRight()
                ? (imageWidth - TAB_SPACING * (7 - col) + 1)
                : (TAB_SPACING * col);
        int x = leftPos + relX;
        int y = isTop ? (topPos - 28) : (topPos + imageHeight - 4);
        drawAnimatedVanillaTab(graphics, isTop, col, x, y, leftPos, topPos, imageWidth, imageHeight,
                tab.getIconItem(), progress, becomingSelected, selectedPass);
    }

    private static void drawAnimatedVanillaTab(GuiGraphics graphics, boolean isTop, int col, int x, int baseY,
                                               int leftPos, int topPos, int imageWidth, int imageHeight,
                                               ItemStack icon, float progress, boolean becomingSelected,
                                               boolean selectedPass) {
        if (becomingSelected != selectedPass) {
            return;
        }
        float t = sampleCurve(TAB_SLIDE_CURVE, progress);
        // Vanilla top_unselected opaqueY=[2..31] (2px below selected), bottom_unselected opaqueY=[0..27] (4px above selected)
        int maxSlide = isTop ? 2 : 4;
        int remaining = Math.round((1.0F - t) * maxSlide);
        int iconY = isTop ? (baseY + 8) : (baseY + 6);

        if (becomingSelected) {
            // 1. Connecting seam into the panel border appears immediately on click and stays fixed
            if (isTop) {
                graphics.enableScissor(leftPos - 10, topPos, leftPos + imageWidth + 10, topPos + 4);
            } else {
                graphics.enableScissor(leftPos - 10, topPos + imageHeight - 4, leftPos + imageWidth + 10, topPos + imageHeight);
            }
            GuiCompat.blitVanillaTab(graphics, isTop, true, col, x, baseY);
            graphics.disableScissor();

            // 2. Outer whiter tab body slides smoothly out to full selected height with no fade
            int selY = isTop ? (baseY + remaining) : (baseY - remaining);
            if (isTop) {
                graphics.enableScissor(leftPos - 10, topPos - 36, leftPos + imageWidth + 10, topPos);
            } else {
                graphics.enableScissor(leftPos - 10, topPos + imageHeight, leftPos + imageWidth + 10, topPos + imageHeight + 36);
            }
            GuiCompat.blitVanillaTab(graphics, isTop, true, col, x, selY);
            graphics.disableScissor();
        } else {
            // Deselecting tab switches to gray immediately and slides smoothly back in behind the panel border
            int unselY = isTop ? (baseY - remaining) : (baseY + remaining);
            if (isTop) {
                graphics.enableScissor(leftPos - 10, topPos - 36, leftPos + imageWidth + 10, topPos);
            } else {
                graphics.enableScissor(leftPos - 10, topPos + imageHeight, leftPos + imageWidth + 10, topPos + imageHeight + 36);
            }
            GuiCompat.blitVanillaTab(graphics, isTop, false, col, x, unselY);
            graphics.disableScissor();
        }

        GuiCompat.renderItem(graphics, icon, x + 5, iconY);
    }

    private static void drawAnimatedGroupTab(GuiGraphics graphics, int slot, int leftPos, int topPos,
                                             int imageWidth, int imageHeight, TabGroup group,
                                             float progress, boolean becomingSelected, boolean selectedPass) {
        if (becomingSelected != selectedPass) {
            return;
        }
        drawGroupTab(graphics, slot, leftPos, topPos, imageHeight, group, becomingSelected);
    }

    private static void renderEditButton(GuiGraphics graphics, int leftPos, int topPos, int imageWidth, int imageHeight,
                                         int mouseX, int mouseY) {
        int x = editButtonX(leftPos, imageWidth);
        int y = editButtonY(topPos, imageHeight);
        boolean hovered = inRect(mouseX, mouseY, x, y, EDIT_BTN_SIZE, EDIT_BTN_SIZE);
        GuiCompat.blitTexture(graphics, hovered ? TEX_EDIT_BTN_HL : TEX_EDIT_BTN, x, y, EDIT_BTN_SIZE, EDIT_BTN_SIZE);
    }

    private static float[] buildSpeedCurve(float[] points, int samples) {
        float[] positions = new float[samples + 1];
        float total = 0.0F;
        for (int i = 1; i <= samples; i++) {
            float time = (i - 0.5F) / samples;
            total += sampleSpeed(points, time) / samples;
            positions[i] = total;
        }
        if (total > 0.0F) {
            for (int i = 0; i <= samples; i++) {
                positions[i] /= total;
            }
        }
        return positions;
    }

    private static float sampleSpeed(float[] points, float time) {
        for (int i = 2; i < points.length; i += 2) {
            if (time <= points[i]) {
                float span = points[i] - points[i - 2];
                float along = span > 0.0F ? (time - points[i - 2]) / span : 1.0F;
                return points[i - 1] + (points[i + 1] - points[i - 1]) * along;
            }
        }
        return points[points.length - 1];
    }

    private static float samplePageSlideCurve(float progress) {
        return sampleCurve(PAGE_SLIDE_CURVE, progress);
    }

    private static float sampleCurve(float[] curve, float progress) {
        int samples = curve.length - 1;
        float scaled = Math.max(0.0F, Math.min(1.0F, progress)) * samples;
        int below = Math.min(samples - 1, (int) scaled);
        float within = scaled - below;
        return curve[below] + (curve[below + 1] - curve[below]) * within;
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0F - Math.max(0.0F, Math.min(1.0F, t));
        return 1.0F - inv * inv * inv;
    }

    private static float easeInOutCubic(float t) {
        float c = Math.max(0.0F, Math.min(1.0F, t));
        return c < 0.5F
                ? 4.0F * c * c * c
                : 1.0F - (float) Math.pow(-2.0F * c + 2.0F, 3.0F) * 0.5F;
    }

    private static float easeOutBack(float t, float overshoot) {
        float c = Math.max(0.0F, Math.min(1.0F, t));
        float c3 = overshoot + 1.0F;
        float inv = c - 1.0F;
        return 1.0F + c3 * inv * inv * inv + overshoot * inv * inv;
    }

    private static float easeInCubic(float t) {
        float c = Math.max(0.0F, Math.min(1.0F, t));
        return c * c * c;
    }

    private static float easeInQuad(float t) {
        float c = Math.max(0.0F, Math.min(1.0F, t));
        return c * c;
    }

    private static int clampPage(int page, int totalItems, int perPage) {
        int pages = Math.max(1, (totalItems + perPage - 1) / perPage);
        return Math.max(0, Math.min(page, pages - 1));
    }

    private static int slotX(int slot, int leftPos) {
        return leftPos + (slot % TOP_SLOTS) * TAB_SPACING;
    }

    private static int slotY(int slot, int topPos, int imageHeight) {
        return slot < TOP_SLOTS ? (topPos - 28) : (topPos + imageHeight - 4);
    }

    private static boolean isHoveringSlot(int slot, int leftPos, int topPos, int imageHeight, double mouseX, double mouseY) {
        int x = slotX(slot, leftPos);
        int y = slotY(slot, topPos, imageHeight);
        return inRect(mouseX, mouseY, x, y, TAB_WIDTH, TAB_HEIGHT);
    }

    private static int editButtonX(int leftPos, int imageWidth) {
        return leftPos + imageWidth - TAB_WIDTH - 3 - EDIT_BTN_SIZE;
    }

    private static int editButtonY(int topPos, int imageHeight) {
        return topPos + imageHeight + 4;
    }

    private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
