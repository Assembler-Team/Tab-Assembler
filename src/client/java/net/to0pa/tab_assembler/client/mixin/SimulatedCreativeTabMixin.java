//? if <26.1 {
package net.to0pa.tab_assembler.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.ItemStack;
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
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

// Smooth-scroll compatibility for Create: Aeronautics / Create: Simulated banner sections.
@ApiStatus.Internal
@Pseudo
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(targets = "dev.simulated_team.simulated.registrate.simulated_tab.SimulatedCreativeTab", remap = false)
abstract class SimulatedCreativeTabMixin {
    @Unique
    private static int tab_assembler$activeScrollOffset;

    @Unique
    private static boolean tab_assembler$gridScissorActive;

    @Unique
    private static int tab_assembler$gridScissorX;

    @Unique
    private static int tab_assembler$gridScissorY;

    @Unique
    private static int tab_assembler$gridScissorW;

    @Unique
    private static int tab_assembler$gridScissorH;

    @Inject(method = "padMenuItems", at = @At("HEAD"), require = 0)
    private static void tab_assembler$onPadMenuItems(List<ItemStack> items, CallbackInfo ci) {
        SimulatedCompat.onSimulatedTabPadded();
    }

    @Inject(method = "renderBanners", at = @At("HEAD"), require = 0)
    private static void tab_assembler$beforeRenderBanners(CreativeModeInventoryScreen screen, GuiGraphics graphics,
                                                          int mouseX, int mouseY, CallbackInfo ci) {
        if (screen instanceof CreativeScrollView view) {
            int fracPx = view.tab_assembler$scrollPixelOffset();
            if (fracPx > 0) {
                tab_assembler$activeScrollOffset = fracPx;
                int clipLeft = view.tab_assembler$leftPos() + 8;
                int clipTop = view.tab_assembler$topPos() + 18;
                int clipRight = view.tab_assembler$leftPos() + 170;
                int clipBottom = view.tab_assembler$topPos() + 106;
                Window window = Minecraft.getInstance().getWindow();
                double scale = window.getGuiScale();
                tab_assembler$gridScissorX = (int) (clipLeft * scale);
                tab_assembler$gridScissorY = (int) (window.getHeight() - clipBottom * scale);
                tab_assembler$gridScissorW = Math.max(0, (int) ((clipRight - clipLeft) * scale));
                tab_assembler$gridScissorH = Math.max(0, (int) ((clipBottom - clipTop) * scale));
                tab_assembler$gridScissorActive = true;
                graphics.enableScissor(clipLeft, clipTop, clipRight, clipBottom);
                return;
            }
        }
        tab_assembler$activeScrollOffset = 0;
        tab_assembler$gridScissorActive = false;
    }

    @ModifyVariable(method = "renderBanners", at = @At("STORE"), ordinal = 3, require = 0)
    private static int tab_assembler$offsetBannerTop(int top) {
        return top - tab_assembler$activeScrollOffset;
    }

    @ModifyConstant(method = "renderBanners", constant = @Constant(intValue = 4), require = 0)
    private static int tab_assembler$allowPeekingBannerRow(int maxRow) {
        return tab_assembler$activeScrollOffset > 0 ? 5 : maxRow;
    }

    @Inject(method = "renderBanners", at = @At("RETURN"), require = 0)
    private static void tab_assembler$afterRenderBanners(CreativeModeInventoryScreen screen, GuiGraphics graphics,
                                                         int mouseX, int mouseY, CallbackInfo ci) {
        if (tab_assembler$gridScissorActive) {
            tab_assembler$gridScissorActive = false;
            tab_assembler$activeScrollOffset = 0;
            graphics.disableScissor();
        }
    }

    @WrapOperation(
            method = "drawAuraText",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;enableScissor(IIII)V"),
            require = 0
    )
    private static void tab_assembler$intersectAuraScissor(int x, int y, int width, int height,
                                                           Operation<Void> original) {
        if (!tab_assembler$gridScissorActive) {
            original.call(x, y, width, height);
            return;
        }
        int x1 = Math.max(x, tab_assembler$gridScissorX);
        int y1 = Math.max(y, tab_assembler$gridScissorY);
        int x2 = Math.min(x + width, tab_assembler$gridScissorX + tab_assembler$gridScissorW);
        int y2 = Math.min(y + height, tab_assembler$gridScissorY + tab_assembler$gridScissorH);
        original.call(x1, y1, Math.max(0, x2 - x1), Math.max(0, y2 - y1));
    }

    @WrapOperation(
            method = "drawAuraText",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;disableScissor()V"),
            require = 0
    )
    private static void tab_assembler$restoreGridScissorAfterAura(Operation<Void> original) {
        if (tab_assembler$gridScissorActive) {
            RenderSystem.enableScissor(
                    tab_assembler$gridScissorX,
                    tab_assembler$gridScissorY,
                    tab_assembler$gridScissorW,
                    tab_assembler$gridScissorH
            );
            return;
        }
        original.call();
    }
}
//?}
