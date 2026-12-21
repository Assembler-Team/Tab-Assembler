package net.to0pa.tab_assembler.client.creative;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
//? if >=26.1 {
/*import net.minecraft.client.renderer.RenderPipelines;
*///?} else {
import com.mojang.blaze3d.systems.RenderSystem;
//?}

import java.util.List;
import java.util.Optional;

public final class GuiCompat {
    //? if <1.20.2 {
    /*private static final ResourceLocation VANILLA_TABS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/container/creative_inventory/tabs.png");
    *///?} else {
    private static final ResourceLocation[] UNSELECTED_TOP = {
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_unselected_1"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_unselected_2"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_unselected_3"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_unselected_4"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_unselected_5"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_unselected_6"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_unselected_7")
    };
    private static final ResourceLocation[] SELECTED_TOP = {
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_selected_1"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_selected_2"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_selected_3"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_selected_4"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_selected_5"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_selected_6"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_selected_7")
    };
    private static final ResourceLocation[] UNSELECTED_BOTTOM = {
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_unselected_1"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_unselected_2"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_unselected_3"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_unselected_4"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_unselected_5"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_unselected_6"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_unselected_7")
    };
    private static final ResourceLocation[] SELECTED_BOTTOM = {
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_selected_1"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_selected_2"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_selected_3"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_selected_4"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_selected_5"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_selected_6"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_bottom_selected_7")
    };
    //?}

    private GuiCompat() {
    }

    public static void blitTexture(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height) {
        blitTextureAlpha(graphics, texture, x, y, width, height, 1.0F);
    }

    public static void blitTextureAlpha(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                                        int width, int height, float alpha) {
        float clamped = Math.max(0.0F, Math.min(1.0F, alpha));
        if (clamped <= 0.005F) {
            return;
        }
        //? if >=26.1 {
        /*int argb = (Math.round(clamped * 255.0F) << 24) | 0xFFFFFF;
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, width, height, width, height, argb);
        *///?} else {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, clamped);
        graphics.blit(texture, x, y, 0.0F, 0.0F, width, height, width, height);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        //?}
    }

    public static void blitRegion(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                                  float u, float v, int width, int height, int texWidth, int texHeight) {
        //? if >=26.1 {
        /*graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, texWidth, texHeight);
        *///?} else {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(texture, x, y, u, v, width, height, texWidth, texHeight);
        //?}
    }

    public static void blitTintedTexture(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height, int rgb) {
        blitTintedTextureAlpha(graphics, texture, x, y, width, height, rgb, 1.0F);
    }

    public static void blitTintedTextureAlpha(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                                              int width, int height, int rgb, float alpha) {
        float clamped = Math.max(0.0F, Math.min(1.0F, alpha));
        if (clamped <= 0.005F) {
            return;
        }
        //? if >=26.1 {
        /*int argb = (Math.round(clamped * 255.0F) << 24) | (rgb & 0xFFFFFF);
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, width, height, width, height, argb);
        *///?} else {
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(r, g, b, clamped);
        graphics.blit(texture, x, y, 0.0F, 0.0F, width, height, width, height);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        //?}
    }

    public static void blitVanillaTab(GuiGraphics graphics, boolean isTop, boolean isSelected, int column, int x, int y) {
        int col = Math.max(0, Math.min(6, column));
        //? if >=26.1 {
        /*ResourceLocation sprite = isTop
                ? (isSelected ? SELECTED_TOP[col] : UNSELECTED_TOP[col])
                : (isSelected ? SELECTED_BOTTOM[col] : UNSELECTED_BOTTOM[col]);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, 26, 32);
        *///?} elif >=1.20.2 {
        ResourceLocation sprite = isTop
                ? (isSelected ? SELECTED_TOP[col] : UNSELECTED_TOP[col])
                : (isSelected ? SELECTED_BOTTOM[col] : UNSELECTED_BOTTOM[col]);
        RenderSystem.enableBlend();
        graphics.blitSprite(sprite, x, y, 26, 32);
        //?} else {
        /*int u = col * 26;
        int v = 0;
        if (isSelected) {
            v += 32;
        }
        if (!isTop) {
            v += 64;
        }
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(VANILLA_TABS_TEXTURE, x, y, u, v, 26, 32);
        *///?}
    }

    public static void renderItem(GuiGraphics graphics, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) {
            return;
        }
        //? if >=26.1 {
        /*graphics.item(stack, x, y);
        *///?} else {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 100.0F);
        graphics.renderItem(stack, x, y);
        graphics.pose().popPose();
        //?}
    }

    public static void renderItemScaled(GuiGraphics graphics, ItemStack stack, int x, int y, float scale) {
        if (stack.isEmpty() || scale <= 0.02F) {
            return;
        }
        if (scale >= 0.995F) {
            renderItem(graphics, stack, x, y);
            return;
        }
        //? if >=26.1 {
        /*graphics.pose().pushMatrix();
        graphics.pose().translate(x + 8.0F, y + 8.0F);
        graphics.pose().scale(scale, scale);
        graphics.item(stack, -8, -8);
        graphics.pose().popMatrix();
        *///?} else {
        graphics.pose().pushPose();
        graphics.pose().translate(x + 8.0F, y + 8.0F, 100.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.renderItem(stack, -8, -8);
        graphics.pose().popPose();
        //?}
    }

    public static void renderTooltip(GuiGraphics graphics, Font font, List<Component> lines, int mouseX, int mouseY) {
        if (lines.isEmpty()) {
            return;
        }
        //? if >=26.1 {
        /*graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
        *///?} else {
        graphics.renderTooltip(font, lines, Optional.empty(), mouseX, mouseY);
        //?}
    }

    public static void drawCenteredString(GuiGraphics graphics, Font font, Component text, int centerX, int y, int color) {
        //? if >=26.1 {
        /*graphics.centeredText(font, text, centerX, y, color);
        *///?} else {
        graphics.drawCenteredString(font, text, centerX, y, color);
        //?}
    }
}
