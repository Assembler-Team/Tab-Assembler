package net.to0pa.tab_assembler.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.to0pa.tab_assembler.client.creative.CreativeScrollView;
import net.to0pa.tab_assembler.client.creative.CreativeTabBarController;
import net.to0pa.tab_assembler.client.creative.GuiCompat;
import net.to0pa.tab_assembler.client.creative.SimulatedCompat;
import net.to0pa.tab_assembler.client.creative.UnusualFurnitureCompat;
import net.to0pa.tab_assembler.client.data.CustomTab;
import net.to0pa.tab_assembler.client.data.RegistryCompat;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import net.to0pa.tab_assembler.client.ui.NewModsPromptScreen;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

//? if >=26.1 {
/*import net.minecraft.client.input.MouseButtonEvent;
*///?}

//? if fabric && >=26.1 {
/*import net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen;
import net.fabricmc.fabric.impl.creativetab.FabricCreativeModeTabImpl;
*///?} elif fabric && >=1.21 {
import net.fabricmc.fabric.api.client.itemgroup.v1.FabricCreativeInventoryScreen;
import net.fabricmc.fabric.impl.itemgroup.FabricItemGroupImpl;
//?} elif fabric {
/*import net.fabricmc.fabric.impl.client.itemgroup.CreativeGuiExtensions;
import net.fabricmc.fabric.impl.itemgroup.FabricItemGroup;
*///?} elif neoforge {
/*import net.neoforged.neoforge.client.gui.CreativeTabsScreenPage;
*///?} elif forge {
/*import net.minecraftforge.client.gui.CreativeTabsScreenPage;
*///?}

@ApiStatus.Internal
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeModeInventoryScreenMixin extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> implements CreativeScrollView {
    @Shadow
    @Final
    static SimpleContainer CONTAINER;

    @Shadow
    private static CreativeModeTab selectedTab;

    @Shadow
    private float scrollOffs;

    @Shadow
    private boolean scrolling;

    @Shadow
    protected abstract boolean canScroll();

    @Shadow
    protected abstract void selectTab(CreativeModeTab tab);

    @Unique
    private static @Nullable ResourceLocation tab_assembler$lastSelectedTabId;

    @Unique
    private @Nullable CreativeModeTab tab_assembler$prevSelectedTab;

    @Unique
    private boolean tab_assembler$initializedOnce;

    @Unique
    private boolean tab_assembler$disableSmoothScrollForTab;

    @Unique
    private float tab_assembler$targetScroll;

    @Unique
    private float tab_assembler$visualScroll;

    @Unique
    private float tab_assembler$lastAppliedScroll;

    @Unique
    private long tab_assembler$lastScrollFrameNanos;

    @Unique
    private boolean tab_assembler$scrollInitialized;

    @Unique
    private boolean tab_assembler$wasDraggingScrollbar;

    @Unique
    private int tab_assembler$scrollBaseRow;

    @Unique
    private int tab_assembler$scrollPixelOffset;

    @Unique
    private int tab_assembler$lastItemsSize = -1;

    //? if forge || neoforge {
    /*@Shadow(remap = false)
    @Final
    private List<CreativeTabsScreenPage> pages;

    @Shadow(remap = false)
    private CreativeTabsScreenPage currentPage;

    @Unique
    private @Nullable Button tab_assembler$prevPageButton;

    @Unique
    private @Nullable Button tab_assembler$nextPageButton;
    *///?}

    private CreativeModeInventoryScreenMixin(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void tab_assembler$onInit(CallbackInfo ci) {
        boolean firstInit = !this.tab_assembler$initializedOnce;
        this.tab_assembler$initializedOnce = true;
        CreativeTabBarController.onScreenInit(firstInit);
        this.tab_assembler$scrollInitialized = false;
        this.tab_assembler$wasDraggingScrollbar = false;
        this.tab_assembler$scrollPixelOffset = 0;
        this.tab_assembler$lastItemsSize = -1;
        this.tab_assembler$lastScrollFrameNanos = 0L;

        tab_assembler$restoreSelectedTab();
        this.tab_assembler$disableSmoothScrollForTab = tab_assembler$detectForeignSectionedTab();

        //? if fabric {
        // Remove Fabric API's built-in page buttons (10x12 at leftPos+171, topPos+4) so ours take their exact slot
        List<GuiEventListener> toRemove = new ArrayList<>();
        for (GuiEventListener child : children()) {
            if (child instanceof Button button
                    && button.getWidth() == 10 && button.getHeight() == 12
                    && button.getY() == topPos + 4
                    && (button.getX() == leftPos + 171 || button.getX() == leftPos + 181)) {
                toRemove.add(child);
            }
        }
        for (GuiEventListener child : toRemove) {
            removeWidget(child);
        }
        //?} else {
        /*// Remove Forge/NeoForge's built-in page buttons (20x20 at topPos-50) and collapse loader pages so only our page UI shows
        List<GuiEventListener> toRemove = new ArrayList<>();
        for (GuiEventListener child : children()) {
            if (child instanceof Button button
                    && button.getWidth() == 20 && button.getHeight() == 20
                    && button.getY() == topPos - 50) {
                toRemove.add(child);
            }
        }
        for (GuiEventListener child : toRemove) {
            removeWidget(child);
        }
        pages.clear();
        CreativeTabsScreenPage specialOnlyPage = new CreativeTabsScreenPage(List.of());
        pages.add(specialOnlyPage);
        currentPage = specialOnlyPage;

        tab_assembler$prevPageButton = addRenderableWidget(
                Button.builder(Component.literal("<"), button -> CreativeTabBarController.prevPage())
                        .pos(leftPos, topPos - 50)
                        .size(20, 20)
                        .build()
        );
        tab_assembler$nextPageButton = addRenderableWidget(
                Button.builder(Component.literal(">"), button -> CreativeTabBarController.nextPage())
                        .pos(leftPos + imageWidth - 20, topPos - 50)
                        .size(20, 20)
                        .build()
        );
        tab_assembler$syncPageButtons();
        *///?}
    }

    /**
     * Custom tabs are rebuilt whenever they are edited, so the selected tab may be an outdated copy, hidden or gone.
     */
    @Unique
    private void tab_assembler$restoreSelectedTab() {
        if (selectedTab == null || TabGroupManager.isSpecialTab(selectedTab)) {
            return;
        }

        TabGroupManager manager = TabGroupManager.get();
        Optional<ResourceLocation> selectedId = RegistryCompat.getTabId(selectedTab);
        if (selectedId.isEmpty()) {
            selectedId = Optional.ofNullable(tab_assembler$lastSelectedTabId)
                    .filter(id -> manager.findCustomTab(id).isPresent());
        }

        if (selectedId.isEmpty() || manager.isTabHidden(selectedId.get())) {
            tab_assembler$selectTabFromGroup(manager.firstVisibleTab().orElseGet(CreativeModeTabs::searchTab));
            return;
        }
        manager.findCustomTab(selectedId.get())
                .filter(updatedTab -> updatedTab != selectedTab)
                .ifPresent(this::tab_assembler$selectTabFromGroup);
    }

    @Unique
    private void tab_assembler$syncPageButtons() {
        //? if forge || neoforge {
        /*boolean multiPage = CreativeTabBarController.pageCount() > 1;
        if (tab_assembler$prevPageButton != null) {
            tab_assembler$prevPageButton.visible = multiPage;
            tab_assembler$prevPageButton.active = CreativeTabBarController.canPrevPage();
        }
        if (tab_assembler$nextPageButton != null) {
            tab_assembler$nextPageButton.visible = multiPage;
            tab_assembler$nextPageButton.active = CreativeTabBarController.canNextPage();
        }
        *///?}
    }

    @Unique
    private void tab_assembler$renderPageLabel(GuiGraphics graphics) {
        //? if forge || neoforge {
        /*CreativeTabBarController.renderForgePageLabel(graphics, font, leftPos, topPos, imageWidth);
        *///?}
    }

    @Unique
    private void tab_assembler$selectTabFromGroup(CreativeModeTab tab) {
        boolean isCustom = TabGroupManager.get().findCustomTabId(tab).isPresent();
        //? if fabric && >=26.1 {
        /*FabricCreativeModeInventoryScreen fabricScreen = (FabricCreativeModeInventoryScreen) (Object) this;
        if (isCustom) {
            ((FabricCreativeModeTabImpl) tab).fabric_setPage(fabricScreen.getCurrentPage());
        } else {
            int fabricPage = fabricScreen.getPage(tab);
            if (fabricPage >= 0 && fabricPage != fabricScreen.getCurrentPage()) {
                fabricScreen.switchToPage(fabricPage);
            }
        }
        *///?} elif fabric && >=1.21 {
        FabricCreativeInventoryScreen fabricScreen = (FabricCreativeInventoryScreen) this;
        if (isCustom) {
            ((FabricItemGroupImpl) tab).fabric_setPage(fabricScreen.getCurrentPage());
        } else {
            int fabricPage = fabricScreen.getPage(tab);
            if (fabricPage >= 0 && fabricPage != fabricScreen.getCurrentPage()) {
                fabricScreen.switchToPage(fabricPage);
            }
        }
        //?} elif fabric {
        /*CreativeGuiExtensions fabricScreen = (CreativeGuiExtensions) (Object) this;
        if (isCustom) {
            ((FabricItemGroup) tab).setPage(fabricScreen.fabric_currentPage());
        } else {
            int fabricPage = ((FabricItemGroup) tab).getPage();
            while (fabricPage > fabricScreen.fabric_currentPage()) {
                int before = fabricScreen.fabric_currentPage();
                fabricScreen.fabric_nextPage();
                if (fabricScreen.fabric_currentPage() == before) {
                    break;
                }
            }
            while (fabricPage < fabricScreen.fabric_currentPage()) {
                int before = fabricScreen.fabric_currentPage();
                fabricScreen.fabric_previousPage();
                if (fabricScreen.fabric_currentPage() == before) {
                    break;
                }
            }
        }
        *///?}
        this.selectTab(tab);
    }

    @Inject(method = "selectTab", at = @At("HEAD"))
    private void tab_assembler$beforeSelectTab(CreativeModeTab tab, CallbackInfo ci) {
        this.tab_assembler$prevSelectedTab = selectedTab;
        SimulatedCompat.onBeforeSelectTab();
    }

    @Inject(method = "selectTab", at = @At("TAIL"))
    private void tab_assembler$onSelectTab(CreativeModeTab tab, CallbackInfo ci) {
        if (!TabGroupManager.isSpecialTab(tab)) {
            tab_assembler$lastSelectedTabId = RegistryCompat.getTabId(tab).orElse(null);
        }
        TabGroupManager.get().rememberSelectedTab(tab);
        CreativeTabBarController.onTabSelected(this.tab_assembler$prevSelectedTab, tab);
        this.tab_assembler$targetScroll = this.scrollOffs;
        this.tab_assembler$visualScroll = this.scrollOffs;
        this.tab_assembler$lastAppliedScroll = this.scrollOffs;
        this.tab_assembler$scrollPixelOffset = 0;
        this.tab_assembler$lastItemsSize = this.menu.items.size();
        this.tab_assembler$scrollInitialized = true;
        this.tab_assembler$disableSmoothScrollForTab = tab_assembler$detectForeignSectionedTab();
    }

    @Unique
    private int tab_assembler$maxScrollRows() {
        return Math.max(0, (this.menu.items.size() + 8) / 9 - 5);
    }

    @Unique
    private boolean tab_assembler$canSmoothScroll() {
        return this.canScroll()
                && TabGroupManager.get().animationsEnabled()
                && !this.tab_assembler$disableSmoothScrollForTab;
    }

    @Unique
    private boolean tab_assembler$detectForeignSectionedTab() {
        if (selectedTab == null || TabGroupManager.isSpecialTab(selectedTab)) {
            return false;
        }
        if (TabGroupManager.get().findCustomTabId(selectedTab).isPresent()
                || SimulatedCompat.isActiveForSelectedTab()) {
            return false;
        }
        for (ItemStack stack : this.menu.items) {
            if (stack.isEmpty()) {
                return true;
            }
        }
        int maxRows = tab_assembler$maxScrollRows();
        int baseRow = maxRows > 0
                ? Math.max(0, Math.min(maxRows, (int) (this.scrollOffs * maxRows + 0.5D)))
                : 0;
        int startIdx = baseRow * 9;
        int slots = Math.min(45, CONTAINER.getContainerSize());
        for (int i = 0; i < slots; i++) {
            int itemIdx = startIdx + i;
            boolean expectedEmpty = itemIdx >= this.menu.items.size() || this.menu.items.get(itemIdx).isEmpty();
            if (CONTAINER.getItem(i).isEmpty() != expectedEmpty) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private boolean tab_assembler$handleSmoothScroll(double deltaY) {
        if (!tab_assembler$canSmoothScroll()) {
            return false;
        }
        int maxRows = tab_assembler$maxScrollRows();
        if (maxRows <= 0) {
            return false;
        }
        if (!this.tab_assembler$scrollInitialized
                || Math.abs(this.scrollOffs - this.tab_assembler$lastAppliedScroll) > 1.0E-4F) {
            this.tab_assembler$targetScroll = this.scrollOffs;
            this.tab_assembler$visualScroll = this.scrollOffs;
            this.tab_assembler$lastAppliedScroll = this.scrollOffs;
            this.tab_assembler$scrollInitialized = true;
        }
        this.tab_assembler$targetScroll = Mth.clamp(
                this.tab_assembler$targetScroll - (float) (deltaY / maxRows), 0.0F, 1.0F);
        return true;
    }

    @Unique
    private void tab_assembler$updateSmoothScroll() {
        long now = System.nanoTime();
        float dt = this.tab_assembler$lastScrollFrameNanos == 0L
                ? 0.016F
                : Math.min(0.05F, Math.max(0.0F, (now - this.tab_assembler$lastScrollFrameNanos) / 1_000_000_000.0F));
        this.tab_assembler$lastScrollFrameNanos = now;

        int itemsSize = this.menu.items.size();
        int maxRows = tab_assembler$maxScrollRows();
        if (this.tab_assembler$lastItemsSize != itemsSize) {
            this.tab_assembler$lastItemsSize = itemsSize;
            this.tab_assembler$disableSmoothScrollForTab = tab_assembler$detectForeignSectionedTab();
            this.tab_assembler$targetScroll = this.scrollOffs;
            this.tab_assembler$visualScroll = this.scrollOffs;
            this.tab_assembler$lastAppliedScroll = this.scrollOffs;
            this.tab_assembler$scrollPixelOffset = 0;
            this.tab_assembler$wasDraggingScrollbar = false;
            this.tab_assembler$scrollInitialized = true;
            return;
        }

        if (!tab_assembler$canSmoothScroll() || maxRows <= 0) {
            this.tab_assembler$targetScroll = this.scrollOffs;
            this.tab_assembler$visualScroll = this.scrollOffs;
            this.tab_assembler$lastAppliedScroll = this.scrollOffs;
            this.tab_assembler$scrollPixelOffset = 0;
            this.tab_assembler$wasDraggingScrollbar = false;
            this.tab_assembler$scrollInitialized = true;
            return;
        }

        if (this.scrolling) {
            this.tab_assembler$wasDraggingScrollbar = true;
            this.tab_assembler$targetScroll = this.scrollOffs;
            this.tab_assembler$visualScroll = this.scrollOffs;
            this.tab_assembler$lastAppliedScroll = this.scrollOffs;
            this.tab_assembler$scrollInitialized = true;
            tab_assembler$applySubRowScroll(this.scrollOffs, maxRows);
            return;
        }

        if (this.tab_assembler$wasDraggingScrollbar) {
            this.tab_assembler$wasDraggingScrollbar = false;
            int nearestRow = Math.max(0, Math.min(maxRows, Math.round(this.scrollOffs * maxRows)));
            this.tab_assembler$targetScroll = nearestRow / (float) maxRows;
            this.tab_assembler$visualScroll = this.scrollOffs;
            this.tab_assembler$lastAppliedScroll = this.scrollOffs;
            this.tab_assembler$scrollInitialized = true;
        } else if (!this.tab_assembler$scrollInitialized
                || Math.abs(this.scrollOffs - this.tab_assembler$lastAppliedScroll) > 1.0E-4F) {
            this.tab_assembler$targetScroll = this.scrollOffs;
            this.tab_assembler$visualScroll = this.scrollOffs;
            this.tab_assembler$lastAppliedScroll = this.scrollOffs;
            this.tab_assembler$scrollPixelOffset = 0;
            this.tab_assembler$scrollInitialized = true;
            return;
        }

        float diff = this.tab_assembler$targetScroll - this.tab_assembler$visualScroll;
        float settleThreshold = 0.35F / (maxRows * 18.0F);
        if (Math.abs(diff) <= settleThreshold) {
            boolean needsFinalApply = diff != 0.0F || this.tab_assembler$scrollPixelOffset != 0;
            this.tab_assembler$visualScroll = this.tab_assembler$targetScroll;
            this.scrollOffs = this.tab_assembler$visualScroll;
            this.tab_assembler$lastAppliedScroll = this.tab_assembler$visualScroll;
            this.tab_assembler$scrollPixelOffset = 0;
            if (needsFinalApply) {
                this.menu.scrollTo(this.tab_assembler$visualScroll);
            }
            return;
        }

        float alpha = 1.0F - (float) Math.exp(-20.0F * dt);
        this.tab_assembler$visualScroll += diff * alpha;
        this.scrollOffs = this.tab_assembler$visualScroll;
        this.tab_assembler$lastAppliedScroll = this.tab_assembler$visualScroll;
        tab_assembler$applySubRowScroll(this.tab_assembler$visualScroll, maxRows);
    }

    @Unique
    private void tab_assembler$applySubRowScroll(float scrollValue, int maxRows) {
        float exactRow = Mth.clamp(scrollValue, 0.0F, 1.0F) * maxRows;
        int baseRow = Math.max(0, Math.min(maxRows, (int) Math.floor(exactRow)));
        int fracPx = Math.round((exactRow - baseRow) * 18.0F);
        if (fracPx >= 18 && baseRow < maxRows) {
            baseRow++;
            fracPx = 0;
        }
        this.tab_assembler$scrollBaseRow = baseRow;
        this.tab_assembler$scrollPixelOffset = fracPx;
        this.menu.scrollTo(baseRow / (float) maxRows);
    }

    @Unique
    private void tab_assembler$renderScrolledSlotBackground(GuiGraphics graphics) {
        int fracPx = this.tab_assembler$scrollPixelOffset;
        if (fracPx <= 0) {
            return;
        }
        // Keep the top dark line (y=17) and bottom white line (y=106) fixed outside the scissor region
        graphics.enableScissor(this.leftPos + 8, this.topPos + 18, this.leftPos + 170, this.topPos + 106);
        GuiCompat.blitRegion(graphics, GuiCompat.creativeTabBackground(selectedTab),
                this.leftPos + 8, this.topPos + 17 - fracPx, 8.0F, 17.0F, 162, 90, 256, 256);
        GuiCompat.blitRegion(graphics, GuiCompat.creativeTabBackground(selectedTab),
                this.leftPos + 8, this.topPos + 17 + 90 - fracPx, 8.0F, 17.0F, 162, 18, 256, 256);
        if (UnusualFurnitureCompat.isActive()) {
            int peekRow = this.tab_assembler$scrollBaseRow + 5;
            int peekY = this.topPos + 17 + 90 - fracPx;
            for (int col = 0; col < 9; col++) {
                int idx = peekRow * 9 + col;
                if (idx >= 0 && idx < this.menu.items.size()) {
                    ResourceLocation sprite = UnusualFurnitureCompat.slotSpriteFor(this.menu.items.get(idx));
                    if (sprite != null) {
                        GuiCompat.blitGuiSprite(graphics, sprite, this.leftPos + 8 + col * 18, peekY, 18, 18);
                    }
                }
            }
        }
        graphics.disableScissor();
    }

    @Unique
    private int tab_assembler$currentBaseRow() {
        int maxRows = tab_assembler$maxScrollRows();
        if (maxRows <= 0) {
            return 0;
        }
        if (this.tab_assembler$scrollPixelOffset > 0) {
            return this.tab_assembler$scrollBaseRow;
        }
        return Math.max(0, Math.min(maxRows, (int) (this.scrollOffs * maxRows + 0.5D)));
    }

    @Unique
    private void tab_assembler$renderCategoryRowOverlays(GuiGraphics graphics, int mouseX, int mouseY) {
        Map<Integer, CustomTab.CategoryHeader> categories = TabGroupManager.get().customTabCategoryRows(selectedTab);
        if (categories.isEmpty()) {
            return;
        }
        int baseRow = tab_assembler$currentBaseRow();
        int fracPx = this.tab_assembler$scrollPixelOffset;
        int maxVisibleRow = fracPx > 0 ? 5 : 4;
        int clipTop = this.topPos + (fracPx > 0 ? 18 : 17);
        int clipBottom = this.topPos + (fracPx > 0 ? 106 : 107);

        graphics.enableScissor(this.leftPos + 8, clipTop, this.leftPos + 170, clipBottom);
        for (int visibleRow = 0; visibleRow <= maxVisibleRow; visibleRow++) {
            CustomTab.CategoryHeader header = categories.get(baseRow + visibleRow);
            if (header == null) {
                continue;
            }
            int rowTop = this.topPos + 17 + visibleRow * 18 - fracPx;
            graphics.fill(this.leftPos + 8, rowTop, this.leftPos + 170, rowTop + 18, 0xFFC6C6C6);

            boolean hovered = mouseX >= this.leftPos + 8 && mouseX < this.leftPos + 170
                    && mouseY >= Math.max(clipTop, rowTop)
                    && mouseY < Math.min(clipBottom, rowTop + 18);
            int fgColor = hovered ? 0xFF202020 : 0xFF3F3F3F;
            int lineColor = hovered ? 0xFF3F3F3F : 0xFF555555;

            if (header.collapsed()) {
                GuiCompat.drawCollapsedChevron(graphics, this.leftPos + 11, rowTop + 7, fgColor);
            } else {
                GuiCompat.drawExpandedChevron(graphics, this.leftPos + 11, rowTop + 7, fgColor);
            }

            Component label = Component.literal(header.name()).withStyle(ChatFormatting.BOLD);
            int textX = this.leftPos + 20;
            int textY = rowTop + 5;
            GuiCompat.drawString(graphics, this.font, label, textX, textY, fgColor);

            int lineStartX = textX + this.font.width(label) + 4;
            int lineEndX = this.leftPos + 168;
            int lineY = rowTop + 9;
            if (lineStartX < lineEndX) {
                graphics.fill(lineStartX, lineY, lineEndX, lineY + 1, lineColor);
            }
        }
        graphics.disableScissor();
    }

    @Unique
    private boolean tab_assembler$handleCategoryRowClick(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }
        if (mouseX < this.leftPos + 8 || mouseX >= this.leftPos + 170
                || mouseY < this.topPos + 17 || mouseY >= this.topPos + 107) {
            return false;
        }
        Map<Integer, CustomTab.CategoryHeader> categories = TabGroupManager.get().customTabCategoryRows(selectedTab);
        if (categories.isEmpty()) {
            return false;
        }
        int fracPx = this.tab_assembler$scrollPixelOffset;
        int visibleRow = (int) Math.floor((mouseY - (this.topPos + 17) + fracPx) / 18.0D);
        if (visibleRow < 0 || visibleRow > 5) {
            return false;
        }
        CustomTab.CategoryHeader header = categories.get(tab_assembler$currentBaseRow() + visibleRow);
        if (header == null) {
            return false;
        }
        if (TabGroupManager.get().toggleCustomTabCategoryCollapsed(selectedTab, header.entryIndex())) {
            this.menu.items.clear();
            this.menu.items.addAll(selectedTab.getDisplayItems());
            if (!this.canScroll()) {
                this.scrollOffs = 0.0F;
            } else {
                this.scrollOffs = Mth.clamp(this.scrollOffs, 0.0F, 1.0F);
            }
            this.menu.scrollTo(this.scrollOffs);
            this.tab_assembler$targetScroll = this.scrollOffs;
            this.tab_assembler$visualScroll = this.scrollOffs;
            this.tab_assembler$lastAppliedScroll = this.scrollOffs;
            this.tab_assembler$scrollPixelOffset = 0;
            this.tab_assembler$lastItemsSize = this.menu.items.size();
            this.tab_assembler$scrollInitialized = true;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }
        return false;
    }

    @Override
    public boolean tab_assembler$isScrollingCreativeSlot(Slot slot) {
        return this.tab_assembler$scrollPixelOffset > 0
                && slot.container == CONTAINER
                && slot.x >= 9 && slot.x <= 153
                && slot.y >= 18 && slot.y <= 90;
    }

    @Override
    public boolean tab_assembler$isCategoryRowSlot(Slot slot) {
        if (slot.container != CONTAINER || slot.y < 18 || slot.y > 90 || slot.x < 9 || slot.x > 153) {
            return false;
        }
        Map<Integer, CustomTab.CategoryHeader> categories = TabGroupManager.get().customTabCategoryRows(selectedTab);
        if (categories.isEmpty()) {
            return false;
        }
        int visibleRow = (slot.y - 18) / 18;
        return categories.containsKey(tab_assembler$currentBaseRow() + visibleRow);
    }

    @Override
    public int tab_assembler$scrollPixelOffset() {
        return this.tab_assembler$scrollPixelOffset;
    }

    @Override
    public int tab_assembler$scrollBaseRow() {
        return this.tab_assembler$scrollBaseRow;
    }

    @Override
    public int tab_assembler$leftPos() {
        return this.leftPos;
    }

    @Override
    public int tab_assembler$topPos() {
        return this.topPos;
    }

    @Override
    public void tab_assembler$renderPeekingScrollRow(GuiGraphics graphics) {
        int fracPx = this.tab_assembler$scrollPixelOffset;
        if (fracPx <= 0) {
            return;
        }
        int row = this.tab_assembler$scrollBaseRow + 5;
        int y = 18 + 90 - fracPx;
        for (int col = 0; col < 9; col++) {
            int idx = row * 9 + col;
            if (idx >= 0 && idx < this.menu.items.size()) {
                ItemStack stack = this.menu.items.get(idx);
                if (!stack.isEmpty()) {
                    int x = 9 + col * 18;
                    GuiCompat.renderItem(graphics, stack, x, y);
                    GuiCompat.renderItemDecorations(graphics, this.font, stack, x, y);
                    ResourceLocation badge = UnusualFurnitureCompat.badgeSpriteFor(stack);
                    if (badge != null) {
                        GuiCompat.blitGuiSpriteAboveItems(graphics, badge, x + 9, y + 9, 7, 7);
                    }
                }
            }
        }
    }

    //? if >=1.20.2 {
    @WrapMethod(method = "mouseScrolled")
    private boolean tab_assembler$mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY,
                                                Operation<Boolean> original) {
        return tab_assembler$handleSmoothScroll(scrollY) || original.call(mouseX, mouseY, scrollX, scrollY);
    }
    //?} else {
    /*@WrapMethod(method = "mouseScrolled")
    private boolean tab_assembler$mouseScrolled(double mouseX, double mouseY, double scrollY,
                                                Operation<Boolean> original) {
        return tab_assembler$handleSmoothScroll(scrollY) || original.call(mouseX, mouseY, scrollY);
    }
    *///?}

    //? if >=26.1 {
    /*@WrapMethod(method = "extractTabButton")
    private void tab_assembler$suppressCategoryTabs(GuiGraphics graphics, int mouseX, int mouseY, CreativeModeTab tab,
                                                    Operation<Void> original) {
        if (TabGroupManager.isSpecialTab(tab) && !CreativeTabBarController.isAnimatingSpecialTab(tab)) {
            original.call(graphics, mouseX, mouseY, tab);
        }
    }

    @Inject(
            method = "extractBackground",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/CreativeModeTab;getBackgroundTexture()Lnet/minecraft/resources/Identifier;")
    )
    private void tab_assembler$renderUnselectedTabs(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        CreativeTabBarController.renderUnselectedTabs(graphics, leftPos, topPos, imageWidth, imageHeight, selectedTab);
    }

    @Inject(
            method = "extractBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V",
                    shift = At.Shift.AFTER
            )
    )
    private void tab_assembler$renderScrolledGrid(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        tab_assembler$renderScrolledSlotBackground(graphics);
        tab_assembler$renderCategoryRowOverlays(graphics, mouseX, mouseY);
    }

    @Inject(method = "extractBackground", at = @At("TAIL"))
    private void tab_assembler$renderSelectedAndControls(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        CreativeTabBarController.renderSelectedAndControls(graphics, leftPos, topPos, imageWidth, imageHeight, selectedTab, mouseX, mouseY);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void tab_assembler$beforeRender(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (TabGroupManager.get().hasPendingNewModTabs()
                && Minecraft.getInstance().screen == (Object) this) {
            Minecraft.getInstance().setScreen(new NewModsPromptScreen((CreativeModeInventoryScreen) (Object) this));
            return;
        }
        tab_assembler$updateSmoothScroll();
        tab_assembler$syncPageButtons();
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void tab_assembler$renderTooltips(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        tab_assembler$renderPageLabel(graphics);
        CreativeTabBarController.renderNewModCallouts(graphics, font, leftPos, topPos, imageHeight);
        CreativeTabBarController.renderTooltips(graphics, font, leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY);
    }

    @WrapMethod(method = "mouseClicked")
    private boolean tab_assembler$mouseClicked(MouseButtonEvent event, boolean doubleClick, Operation<Boolean> original) {
        CreativeTabBarController.dismissNewModCallouts();
        return tab_assembler$handleCategoryRowClick(event.x(), event.y(), event.button())
                || CreativeTabBarController.handleMouseClicked(
                        (CreativeModeInventoryScreen) (Object) this,
                        leftPos, topPos, imageWidth, imageHeight,
                        event.x(), event.y(), event.button(),
                        this::tab_assembler$selectTabFromGroup)
                || original.call(event, doubleClick);
    }

    @ModifyReturnValue(method = "hasClickedOutside", at = @At("RETURN"))
    private boolean tab_assembler$hasClickedOutside(boolean original, double mouseX, double mouseY, int left, int top) {
        return original
                && !CreativeTabBarController.isMouseOverCustomUi(leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY);
    }
    *///?} else {
    @WrapMethod(method = "renderTabButton")
    private void tab_assembler$suppressCategoryTabs(GuiGraphics graphics, CreativeModeTab tab,
                                                    Operation<Void> original) {
        if (TabGroupManager.isSpecialTab(tab) && !CreativeTabBarController.isAnimatingSpecialTab(tab)) {
            original.call(graphics, tab);
        }
    }

    @Inject(method = "renderBg", at = @At("HEAD"))
    private void tab_assembler$renderUnselectedTabs(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        CreativeTabBarController.renderUnselectedTabs(graphics, leftPos, topPos, imageWidth, imageHeight, selectedTab);
    }

    @Inject(
            method = "renderBg",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/EditBox;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V")
    )
    private void tab_assembler$renderScrolledGrid(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        tab_assembler$renderScrolledSlotBackground(graphics);
        tab_assembler$renderCategoryRowOverlays(graphics, mouseX, mouseY);
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void tab_assembler$renderSelectedAndControls(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        CreativeTabBarController.renderSelectedAndControls(graphics, leftPos, topPos, imageWidth, imageHeight, selectedTab, mouseX, mouseY);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void tab_assembler$beforeRender(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (TabGroupManager.get().hasPendingNewModTabs()
                && Minecraft.getInstance().screen == (Object) this) {
            Minecraft.getInstance().setScreen(new NewModsPromptScreen((CreativeModeInventoryScreen) (Object) this));
            return;
        }
        tab_assembler$updateSmoothScroll();
        tab_assembler$syncPageButtons();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void tab_assembler$renderTooltips(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        tab_assembler$renderPageLabel(graphics);
        CreativeTabBarController.renderNewModCallouts(graphics, font, leftPos, topPos, imageHeight);
        CreativeTabBarController.renderTooltips(graphics, font, leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY);
    }

    @WrapMethod(method = "mouseClicked")
    private boolean tab_assembler$mouseClicked(double mouseX, double mouseY, int button, Operation<Boolean> original) {
        CreativeTabBarController.dismissNewModCallouts();
        return tab_assembler$handleCategoryRowClick(mouseX, mouseY, button)
                || CreativeTabBarController.handleMouseClicked(
                        (CreativeModeInventoryScreen) (Object) this,
                        leftPos, topPos, imageWidth, imageHeight,
                        mouseX, mouseY, button,
                        this::tab_assembler$selectTabFromGroup)
                || original.call(mouseX, mouseY, button);
    }

    @ModifyReturnValue(method = "hasClickedOutside", at = @At("RETURN"))
    private boolean tab_assembler$hasClickedOutside(boolean original, double mouseX, double mouseY, int left, int top, int button) {
        return original
                && !CreativeTabBarController.isMouseOverCustomUi(leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY);
    }
    //?}

    @ModifyReturnValue(method = "checkTabClicked", at = @At("RETURN"))
    private boolean tab_assembler$suppressCategoryClicks(boolean original, CreativeModeTab tab, double relX, double relY) {
        return original && TabGroupManager.isSpecialTab(tab);
    }

    @WrapMethod(method = "checkTabHovering")
    private boolean tab_assembler$suppressCategoryHovering(GuiGraphics graphics, CreativeModeTab tab, int mouseX, int mouseY,
                                                           Operation<Boolean> original) {
        return TabGroupManager.isSpecialTab(tab) && original.call(graphics, tab, mouseX, mouseY);
    }
}
