package net.to0pa.tab_assembler.client.mixin;

import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTab;
import net.to0pa.tab_assembler.client.creative.CreativeTabBarController;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

//? if >=26.1 {
/*import net.minecraft.client.input.MouseButtonEvent;
*///?}

//? if fabric && >=26.1 {
/*import net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen;
*///?} elif fabric && >=1.21 {
import net.fabricmc.fabric.api.client.itemgroup.v1.FabricCreativeInventoryScreen;
//?} elif neoforge {
/*import net.neoforged.neoforge.client.gui.CreativeTabsScreenPage;
*///?} elif forge {
/*import net.minecraftforge.client.gui.CreativeTabsScreenPage;
*///?}

@ApiStatus.Internal
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
    @Shadow
    private static CreativeModeTab selectedTab;

    @Shadow
    protected abstract void selectTab(CreativeModeTab tab);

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
        CreativeTabBarController.onScreenInit();

        //? if fabric {
        // Remove Fabric API's built-in page buttons (10x12 at leftPos+171, topPos+4) so ours take their exact slot
        List<GuiEventListener> toRemove = new ArrayList<>();
        for (GuiEventListener child : children()) {
            if (child instanceof Button btn
                    && btn.getWidth() == 10 && btn.getHeight() == 12
                    && btn.getY() == topPos + 4
                    && (btn.getX() == leftPos + 171 || btn.getX() == leftPos + 181)) {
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
            if (child instanceof Button btn
                    && btn.getWidth() == 20 && btn.getHeight() == 20
                    && btn.getY() == topPos - 50) {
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
                Button.builder(Component.literal("<"), b -> CreativeTabBarController.prevPage())
                        .pos(leftPos, topPos - 50)
                        .size(20, 20)
                        .build()
        );
        tab_assembler$nextPageButton = addRenderableWidget(
                Button.builder(Component.literal(">"), b -> CreativeTabBarController.nextPage())
                        .pos(leftPos + imageWidth - 20, topPos - 50)
                        .size(20, 20)
                        .build()
        );
        tab_assembler$syncPageButtons();
        *///?}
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
        //? if fabric && >=26.1 {
        /*FabricCreativeModeInventoryScreen fabricScreen = (FabricCreativeModeInventoryScreen) (Object) this;
        int fabricPage = fabricScreen.getPage(tab);
        if (fabricPage >= 0 && fabricPage != fabricScreen.getCurrentPage()) {
            fabricScreen.switchToPage(fabricPage);
        }
        *///?} elif fabric && >=1.21 {
        FabricCreativeInventoryScreen fabricScreen = (FabricCreativeInventoryScreen) (Object) this;
        int fabricPage = fabricScreen.getPage(tab);
        if (fabricPage >= 0 && fabricPage != fabricScreen.getCurrentPage()) {
            fabricScreen.switchToPage(fabricPage);
        }
        //?}
        this.selectTab(tab);
    }

    @Inject(method = "selectTab", at = @At("TAIL"))
    private void tab_assembler$onSelectTab(CreativeModeTab tab, CallbackInfo ci) {
        TabGroupManager.get().rememberSelectedTab(tab);
    }

    //? if >=26.1 {
    /*@Inject(method = "extractTabButton", at = @At("HEAD"), cancellable = true)
    private void tab_assembler$suppressCategoryTabs(GuiGraphics graphics, int mouseX, int mouseY, CreativeModeTab tab, CallbackInfo ci) {
        if (!TabGroupManager.isSpecialTab(tab)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "extractBackground",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/CreativeModeTab;getBackgroundTexture()Lnet/minecraft/resources/Identifier;")
    )
    private void tab_assembler$renderUnselectedTabs(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        CreativeTabBarController.renderUnselectedTabs(graphics, leftPos, topPos, imageWidth, imageHeight, selectedTab);
    }

    @Inject(method = "extractBackground", at = @At("TAIL"))
    private void tab_assembler$renderSelectedAndControls(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        CreativeTabBarController.renderSelectedAndControls(graphics, leftPos, topPos, imageWidth, imageHeight, selectedTab, mouseX, mouseY);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void tab_assembler$beforeRender(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        tab_assembler$syncPageButtons();
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void tab_assembler$renderTooltips(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        tab_assembler$renderPageLabel(graphics);
        CreativeTabBarController.renderTooltips(graphics, font, leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void tab_assembler$mouseClicked(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (CreativeTabBarController.handleMouseClicked(
                (CreativeModeInventoryScreen) (Object) this,
                leftPos, topPos, imageWidth, imageHeight,
                event.x(), event.y(), event.button(),
                this::tab_assembler$selectTabFromGroup)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true)
    private void tab_assembler$hasClickedOutside(double mouseX, double mouseY, int left, int top, CallbackInfoReturnable<Boolean> cir) {
        if (CreativeTabBarController.isMouseOverCustomUi(leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY)) {
            cir.setReturnValue(false);
        }
    }
    *///?} else {
    @Inject(method = "renderTabButton", at = @At("HEAD"), cancellable = true)
    private void tab_assembler$suppressCategoryTabs(GuiGraphics graphics, CreativeModeTab tab, CallbackInfo ci) {
        if (!TabGroupManager.isSpecialTab(tab)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderBg", at = @At("HEAD"))
    private void tab_assembler$renderUnselectedTabs(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        CreativeTabBarController.renderUnselectedTabs(graphics, leftPos, topPos, imageWidth, imageHeight, selectedTab);
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void tab_assembler$renderSelectedAndControls(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        CreativeTabBarController.renderSelectedAndControls(graphics, leftPos, topPos, imageWidth, imageHeight, selectedTab, mouseX, mouseY);
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void tab_assembler$beforeRender(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        tab_assembler$syncPageButtons();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void tab_assembler$renderTooltips(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        tab_assembler$renderPageLabel(graphics);
        CreativeTabBarController.renderTooltips(graphics, font, leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void tab_assembler$mouseClicked(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (CreativeTabBarController.handleMouseClicked(
                (CreativeModeInventoryScreen) (Object) this,
                leftPos, topPos, imageWidth, imageHeight,
                mouseX, mouseY, button,
                this::tab_assembler$selectTabFromGroup)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true)
    private void tab_assembler$hasClickedOutside(double mouseX, double mouseY, int left, int top, int button, CallbackInfoReturnable<Boolean> cir) {
        if (CreativeTabBarController.isMouseOverCustomUi(leftPos, topPos, imageWidth, imageHeight, mouseX, mouseY)) {
            cir.setReturnValue(false);
        }
    }
    //?}

    @Inject(method = "checkTabClicked", at = @At("HEAD"), cancellable = true)
    private void tab_assembler$suppressCategoryClicks(CreativeModeTab tab, double relX, double relY, CallbackInfoReturnable<Boolean> cir) {
        if (!TabGroupManager.isSpecialTab(tab)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "checkTabHovering", at = @At("HEAD"), cancellable = true)
    private void tab_assembler$suppressCategoryHovering(GuiGraphics graphics, CreativeModeTab tab, int mouseX, int mouseY, CallbackInfoReturnable<Boolean> cir) {
        if (!TabGroupManager.isSpecialTab(tab)) {
            cir.setReturnValue(false);
        }
    }
}
