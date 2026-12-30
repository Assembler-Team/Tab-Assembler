//? if <26.1 {
package net.to0pa.tab_assembler.client.mixin;

import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import net.to0pa.tab_assembler.client.creative.CreativeScrollView;
import net.to0pa.tab_assembler.client.creative.SimulatedCompat;
import org.jetbrains.annotations.ApiStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Smooth-scroll compatibility for MilkyWayLib (EXTRACTROOMS and other mods using TabSectionOverlayRenderer).
@ApiStatus.Internal
@Pseudo
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(targets = "net.galaxihd.milkywaylib.client.creativetab.TabSectionOverlayRenderer", remap = false)
abstract class MilkyWayCreativeTabMixin {
    @Unique
    private static int tab_assembler$activeScrollOffset;

    @Unique
    private static boolean tab_assembler$gridScissorActive;

    @Inject(
            method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getInstance()Lnet/minecraft/client/Minecraft;"),
            require = 0
    )
    private static void tab_assembler$beforeRenderBanners(CreativeModeInventoryScreen screen, GuiGraphics graphics,
                                                          int mouseX, int mouseY, CreativeModeTab selectedTab,
                                                          CallbackInfo ci) {
        SimulatedCompat.onSimulatedTabPadded();
        if (screen instanceof CreativeScrollView view) {
            int fracPx = view.tab_assembler$scrollPixelOffset();
            if (fracPx > 0) {
                tab_assembler$activeScrollOffset = fracPx;
                graphics.enableScissor(
                        view.tab_assembler$leftPos() + 8,
                        view.tab_assembler$topPos() + 18,
                        view.tab_assembler$leftPos() + 170,
                        view.tab_assembler$topPos() + 106
                );
                graphics.pose().pushPose();
                graphics.pose().translate(0.0F, -fracPx, 0.0F);
                tab_assembler$gridScissorActive = true;
                return;
            }
        }
        tab_assembler$activeScrollOffset = 0;
        tab_assembler$gridScissorActive = false;
    }

    @ModifyConstant(method = "render", constant = @Constant(intValue = 5), require = 0)
    private static int tab_assembler$allowPeekingBannerRow(int maxRows) {
        return tab_assembler$activeScrollOffset > 0 ? 6 : maxRows;
    }

    @Inject(method = "render", at = @At("RETURN"), require = 0)
    private static void tab_assembler$afterRenderBanners(CreativeModeInventoryScreen screen, GuiGraphics graphics,
                                                         int mouseX, int mouseY, CreativeModeTab selectedTab,
                                                         CallbackInfo ci) {
        if (tab_assembler$gridScissorActive) {
            tab_assembler$gridScissorActive = false;
            tab_assembler$activeScrollOffset = 0;
            graphics.pose().popPose();
            graphics.disableScissor();
        }
    }
}
//?}
