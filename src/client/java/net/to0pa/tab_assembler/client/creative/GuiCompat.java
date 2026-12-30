package net.to0pa.tab_assembler.client.creative;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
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

    //? if >=1.20.2 {
    private static ResourceLocation[] vanillaTabSprites(CreativeModeTab.Row row, TabState state) {
        if (row == CreativeModeTab.Row.TOP) {
            return state.isSelected() ? SELECTED_TOP : UNSELECTED_TOP;
        }
        return state.isSelected() ? SELECTED_BOTTOM : UNSELECTED_BOTTOM;
    }
    //?}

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
        blitRegionAlpha(graphics, texture, x, y, u, v, width, height, texWidth, texHeight, 1.0F);
    }

    public static void blitRegionAlpha(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                                       float u, float v, int width, int height, int texWidth, int texHeight,
                                       float alpha) {
        float clamped = Math.max(0.0F, Math.min(1.0F, alpha));
        if (clamped <= 0.005F) {
            return;
        }
        //? if >=26.1 {
        /*int argb = (Math.round(clamped * 255.0F) << 24) | 0xFFFFFF;
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, texWidth, texHeight, argb);
        *///?} else {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, clamped);
        graphics.blit(texture, x, y, u, v, width, height, texWidth, texHeight);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        //?}
    }

    public static void blitGuiSprite(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height) {
        //? if >=26.1 {
        /*graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height);
        *///?} elif >=1.20.2 {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blitSprite(sprite, x, y, width, height);
        //?}
    }

    public static void blitGuiSpriteAboveItems(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height) {
        //? if >=26.1 {
        /*graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height);
        *///?} elif >=1.20.2 {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blitSprite(sprite, x, y, width, height);
        graphics.pose().popPose();
        //?}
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

    public static void blitVanillaTab(GuiGraphics graphics, CreativeModeTab.Row row, TabState state, int column, int x, int y) {
        blitVanillaTabTintedAlpha(graphics, row, state, column, x, y, 0xFFFFFF, 1.0F);
    }

    public static void blitVanillaTabTintedAlpha(GuiGraphics graphics, CreativeModeTab.Row row, TabState state,
                                                 int column, int x, int y, int rgb, float alpha) {
        float clamped = Math.max(0.0F, Math.min(1.0F, alpha));
        if (clamped <= 0.005F) {
            return;
        }
        int col = Math.max(0, Math.min(6, column));
        //? if >=26.1 {
        /*ResourceLocation sprite = vanillaTabSprites(row, state)[col];
        int argb = (Math.round(clamped * 255.0F) << 24) | (rgb & 0xFFFFFF);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, 26, 32, argb);
        *///?} elif >=1.20.2 {
        ResourceLocation sprite = vanillaTabSprites(row, state)[col];
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(r, g, b, clamped);
        graphics.blitSprite(sprite, x, y, 26, 32);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        //?} else {
        /*int u = col * 26;
        int v = 0;
        if (state.isSelected()) {
            v += 32;
        }
        if (row == CreativeModeTab.Row.BOTTOM) {
            v += 64;
        }
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(r, g, b, clamped);
        graphics.blit(VANILLA_TABS_TEXTURE, x, y, u, v, 26, 32);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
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

    public static void drawString(GuiGraphics graphics, Font font, Component text, int x, int y, int color) {
        //? if >=26.1 {
        /*graphics.text(font, text, x, y, color, false);
        *///?} else {
        graphics.drawString(font, text, x, y, color, false);
        //?}
    }

    public static void drawStringAlpha(GuiGraphics graphics, Font font, Component text, int x, int y, int rgb, float alpha) {
        int alphaInt = Math.round(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
        if (alphaInt < 5) {
            return;
        }
        drawString(graphics, font, text, x, y, (alphaInt << 24) | (rgb & 0xFFFFFF));
    }

    public static void drawCollapsedChevron(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x + 1, y - 1, x + 2, y, color);
        graphics.fill(x + 2, y, x + 3, y + 1, color);
        graphics.fill(x + 3, y + 1, x + 4, y + 2, color);
        graphics.fill(x + 2, y + 2, x + 3, y + 3, color);
        graphics.fill(x + 1, y + 3, x + 2, y + 4, color);
    }

    public static void drawExpandedChevron(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x, y, x + 1, y + 1, color);
        graphics.fill(x + 4, y, x + 5, y + 1, color);
        graphics.fill(x + 1, y + 1, x + 2, y + 2, color);
        graphics.fill(x + 3, y + 1, x + 4, y + 2, color);
        graphics.fill(x + 2, y + 2, x + 3, y + 3, color);
    }

    public static ResourceLocation creativeTabBackground(CreativeModeTab tab) {
        //? if >=1.20.5 {
        return tab.getBackgroundTexture();
        //?} else {
        /*return ResourceLocation.fromNamespaceAndPath("minecraft",
                "textures/gui/container/creative_inventory/tab_" + tab.getBackgroundSuffix());
        *///?}
    }

    public static void renderItemDecorations(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) {
            return;
        }
        //? if >=26.1 {
        /*graphics.itemDecorations(font, stack, x, y);
        *///?} else {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 100.0F);
        graphics.renderItemDecorations(font, stack, x, y);
        graphics.pose().popPose();
        //?}
    }

    public static void enableContainerGridScissor(GuiGraphics graphics, int leftPos, int topPos) {
        // Strictly inside the fixed outer slot borders (top dark line y=17, bottom white line y=106, left x=8, right x=169)
        //? if >=26.1 {
        /*// 26.1+ GuiGraphicsExtractor.enableScissor transforms by pose(), which is already translated by (leftPos, topPos)
        graphics.enableScissor(9, 18, 169, 106);
        *///?} else {
        graphics.enableScissor(leftPos + 9, topPos + 18, leftPos + 169, topPos + 106);
        //?}
    }

    public static void pushTranslate(GuiGraphics graphics, float x, float y) {
        //? if >=26.1 {
        /*graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        *///?} else {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        //?}
    }

    public static void popPose(GuiGraphics graphics) {
        //? if >=26.1 {
        /*graphics.pose().popMatrix();
        *///?} else {
        graphics.pose().popPose();
        //?}
    }
}
