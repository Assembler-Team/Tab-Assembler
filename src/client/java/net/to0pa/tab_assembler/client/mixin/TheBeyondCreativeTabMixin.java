package net.to0pa.tab_assembler.client.mixin;

//? if neoforge && >=1.21 && <26.1 {
/*import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.to0pa.tab_assembler.client.creative.CreativeScrollView;
import net.to0pa.tab_assembler.client.creative.SimulatedCompat;
import org.jetbrains.annotations.ApiStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

// Smooth-scroll compatibility for The Beyond creative tab category/biome headers.
@ApiStatus.Internal
@Pseudo
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(targets = "com.thebeyond.client.event.CreativeTabEvents", remap = false)
abstract class TheBeyondCreativeTabMixin {
    @Unique
    private static boolean tab_assembler$beyondScrollActive;

    @Inject(method = "layout", at = @At("HEAD"), require = 0)
    private static void tab_assembler$onLayout(CallbackInfoReturnable<Collection<ItemStack>> cir) {
        SimulatedCompat.onSimulatedTabPadded();
    }

    @Inject(
            method = "onRenderCreativeInventory",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/client/event/ScreenEvent$Render$Post;getGuiGraphics()Lnet/minecraft/client/gui/GuiGraphics;",
                    shift = At.Shift.AFTER
            ),
            require = 0
    )
    private static void tab_assembler$beforeCategoryHeaders(ScreenEvent.Render.Post event, CallbackInfo ci) {
        if (event.getScreen() instanceof CreativeScrollView view) {
            int fracPx = view.tab_assembler$scrollPixelOffset();
            if (fracPx > 0) {
                GuiGraphics graphics = event.getGuiGraphics();
                graphics.enableScissor(
                        view.tab_assembler$leftPos() + 8,
                        view.tab_assembler$topPos() + 18,
                        view.tab_assembler$leftPos() + 170,
                        view.tab_assembler$topPos() + 106
                );
                graphics.pose().pushPose();
                graphics.pose().translate(0.0F, -fracPx, 0.0F);
                tab_assembler$beyondScrollActive = true;
                return;
            }
        }
        tab_assembler$beyondScrollActive = false;
    }

    @Inject(
            method = "onRenderCreativeInventory",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/thebeyond/client/event/CreativeTabEvents;getTexture()Lnet/minecraft/resources/ResourceLocation;"
            ),
            require = 0
    )
    private static void tab_assembler$afterCategoryHeaders(ScreenEvent.Render.Post event, CallbackInfo ci) {
        if (!tab_assembler$beyondScrollActive) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        if (event.getScreen() instanceof CreativeModeInventoryScreen screen
                && screen instanceof CreativeScrollView view) {
            int peekIdx = (view.tab_assembler$scrollBaseRow() + 5) * 9;
            CreativeModeInventoryScreen.ItemPickerMenu menu = screen.getMenu();
            if (peekIdx >= 0 && peekIdx < menu.items.size()) {
                ItemStack stack = menu.items.get(peekIdx);
                if (stack.has(DataComponents.CUSTOM_NAME)) {
                    Component rawName = stack.get(DataComponents.CUSTOM_NAME);
                    if (rawName != null) {
                        String key = rawName.getString();
                        int leftPos = view.tab_assembler$leftPos();
                        int rowTop = view.tab_assembler$topPos() + 17 + 5 * 18;
                        graphics.fill(leftPos + 8, rowTop, leftPos + 171, rowTop + 18, 0xFFC6C6C6);
                        graphics.blit(
                                ResourceLocation.fromNamespaceAndPath("the_beyond",
                                        "textures/gui/container/creative_inventory/" + key + ".png"),
                                leftPos + 9, rowTop + 1, 0.0F, 0.0F, 16, 16, 16, 16
                        );
                        graphics.drawString(
                                Minecraft.getInstance().font,
                                Component.translatable("inventory.the_beyond.category." + key),
                                leftPos + 28, rowTop + 5, 0xFF404040, false
                        );
                    }
                }
            }
        }
        graphics.pose().popPose();
        graphics.disableScissor();
        tab_assembler$beyondScrollActive = false;
    }
}
*///?}
