package net.to0pa.tab_assembler.client.mixin;

import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.to0pa.tab_assembler.client.creative.CreativeScrollView;
import net.to0pa.tab_assembler.client.creative.GuiCompat;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@ApiStatus.Internal
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Shadow
    protected int leftPos;

    @Shadow
    protected int topPos;

    @Shadow
    protected @Nullable Slot hoveredSlot;

    @Unique
    private boolean tab_assembler$slotScrollActive;

    @Unique
    private boolean tab_assembler$highlightScrollActive;

    @Inject(method = "isHovering(Lnet/minecraft/world/inventory/Slot;DD)Z", at = @At("HEAD"), cancellable = true)
    private void tab_assembler$suppressCategoryRowSlotHover(Slot slot, double mouseX, double mouseY,
                                                            CallbackInfoReturnable<Boolean> cir) {
        if (this instanceof CreativeScrollView view && view.tab_assembler$isCategoryRowSlot(slot)) {
            cir.setReturnValue(false);
        }
    }

    //? if >=26.1 {
    /*@Inject(method = "extractSlotHighlightBack", at = @At("HEAD"))
    private void tab_assembler$beforeHighlightBack(GuiGraphics graphics, CallbackInfo ci) {
        tab_assembler$beginHighlightScroll(graphics);
    }

    @Inject(method = "extractSlotHighlightBack", at = @At("RETURN"))
    private void tab_assembler$afterHighlightBack(GuiGraphics graphics, CallbackInfo ci) {
        tab_assembler$endHighlightScroll(graphics);
    }

    @Inject(method = "extractSlotHighlightFront", at = @At("HEAD"))
    private void tab_assembler$beforeHighlightFront(GuiGraphics graphics, CallbackInfo ci) {
        tab_assembler$beginHighlightScroll(graphics);
    }

    @Inject(method = "extractSlotHighlightFront", at = @At("RETURN"))
    private void tab_assembler$afterHighlightFront(GuiGraphics graphics, CallbackInfo ci) {
        tab_assembler$endHighlightScroll(graphics);
    }

    @Inject(method = "extractSlot", at = @At("HEAD"))
    private void tab_assembler$beforeSlot(GuiGraphics graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        tab_assembler$beginSlotScroll(graphics, slot);
    }

    @Inject(method = "extractSlot", at = @At("RETURN"))
    private void tab_assembler$afterSlot(GuiGraphics graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (this.tab_assembler$slotScrollActive) {
            this.tab_assembler$slotScrollActive = false;
            GuiCompat.popPose(graphics);
            graphics.disableScissor();
        }
    }

    @Inject(method = "extractSlots", at = @At("TAIL"))
    private void tab_assembler$afterAllSlots(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (this instanceof CreativeScrollView view && view.tab_assembler$scrollPixelOffset() > 0) {
            GuiCompat.enableContainerGridScissor(graphics, this.leftPos, this.topPos);
            view.tab_assembler$renderPeekingScrollRow(graphics);
            graphics.disableScissor();
        }
    }
    *///?} else {
    @Inject(method = "renderSlot", at = @At("HEAD"))
    private void tab_assembler$beforeSlot(GuiGraphics graphics, Slot slot, CallbackInfo ci) {
        tab_assembler$beginSlotScroll(graphics, slot);
    }

    @Inject(method = "renderSlot", at = @At("RETURN"))
    private void tab_assembler$afterSlot(GuiGraphics graphics, Slot slot, CallbackInfo ci) {
        if (this.tab_assembler$slotScrollActive) {
            this.tab_assembler$slotScrollActive = false;
            GuiCompat.popPose(graphics);
            if (slot.getContainerSlot() == 44 && this instanceof CreativeScrollView view) {
                view.tab_assembler$renderPeekingScrollRow(graphics);
            }
            graphics.disableScissor();
        }
    }
    //?}

    @Unique
    private void tab_assembler$beginSlotScroll(GuiGraphics graphics, Slot slot) {
        if (this instanceof CreativeScrollView view && view.tab_assembler$isScrollingCreativeSlot(slot)) {
            GuiCompat.enableContainerGridScissor(graphics, this.leftPos, this.topPos);
            GuiCompat.pushTranslate(graphics, 0.0F, -view.tab_assembler$scrollPixelOffset());
            this.tab_assembler$slotScrollActive = true;
        }
    }

    @Unique
    private void tab_assembler$beginHighlightScroll(GuiGraphics graphics) {
        if (this.hoveredSlot != null && this instanceof CreativeScrollView view
                && view.tab_assembler$isScrollingCreativeSlot(this.hoveredSlot)) {
            GuiCompat.enableContainerGridScissor(graphics, this.leftPos, this.topPos);
            GuiCompat.pushTranslate(graphics, 0.0F, -view.tab_assembler$scrollPixelOffset());
            this.tab_assembler$highlightScrollActive = true;
        }
    }

    @Unique
    private void tab_assembler$endHighlightScroll(GuiGraphics graphics) {
        if (this.tab_assembler$highlightScrollActive) {
            this.tab_assembler$highlightScrollActive = false;
            GuiCompat.popPose(graphics);
            graphics.disableScissor();
        }
    }
}
