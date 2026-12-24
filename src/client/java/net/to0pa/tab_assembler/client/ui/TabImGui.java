package net.to0pa.tab_assembler.client.ui;

import com.macuguita.assembler_core.client.api.ImGuiScaling;
import com.macuguita.assembler_core.client.api.render.ImGuiItems;
import com.macuguita.assembler_core.client.api.render.ImGuiSprite;
import com.macuguita.assembler_core.client.api.render.ImGuiText;
//? if <1.20.2 {
/*import com.macuguita.assembler_core.client.api.render.ImGuiTexture;
import com.macuguita.assembler_core.client.api.render.ImGuiTextures;
*///?}
import com.macuguita.assembler_core.client.api.theme.ImGuiFont;
import com.macuguita.assembler_core.client.api.theme.ImGuiTheme;
import com.macuguita.assembler_core.client.api.widget.ImGuiButton;
import com.macuguita.assembler_core.client.api.widget.ImGuiButtonStyle;
import com.macuguita.assembler_core.client.api.widget.ImGuiIcon;
import com.macuguita.assembler_core.client.api.widget.ImGuiPanel;
import com.macuguita.imgui.ImDrawList;
import com.macuguita.imgui.ImGui;
import com.macuguita.imgui.flag.ImGuiCol;
import com.macuguita.imgui.flag.ImGuiCond;
import com.macuguita.imgui.flag.ImGuiStyleVar;
import com.macuguita.imgui.flag.ImGuiWindowFlags;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.to0pa.tab_assembler.TabAssembler;
import net.to0pa.tab_assembler.client.data.TabGroup;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import org.jspecify.annotations.Nullable;

public final class TabImGui {
    public static final int ACCENT_RED = 0xE1062B;
    public static final int ACCENT_RED_LIGHT = 0xFF4252;

    public static final ImGuiTheme THEME = ImGuiTheme.builder(ImGuiTheme.assembler())
            .color(ImGuiCol.TextSelectedBg, ACCENT_RED, 0.55F)
            .color(ImGuiCol.NavHighlight, ACCENT_RED_LIGHT)
            .color(ImGuiCol.Header, ACCENT_RED, 0.6F)
            .color(ImGuiCol.HeaderHovered, ACCENT_RED, 0.8F)
            .color(ImGuiCol.HeaderActive, ACCENT_RED)
            .button(
                    ImGuiButtonStyle.PRIMARY,
                    TabAssembler.id("button_primary"),
                    TabAssembler.id("button_primary_highlighted"),
                    TabAssembler.id("button_primary_disabled")
            )
            .toggle(
                    TabAssembler.id("toggle_on"),
                    TabAssembler.id("toggle_off")
            )
            .textField(
                    TabAssembler.id("text_field"),
                    TabAssembler.id("text_field_focused")
            )
            .build()
            .withFont(ImGuiFont.minecraft());

    public static final ResourceLocation SPRITE_GROUP_PREVIEW = TabAssembler.id("group_preview");
    //? if >=1.20.2 {
    private static final ResourceLocation SPRITE_SOBER_TAB_PREVIEW =
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/creative_inventory/tab_top_selected_2");
    //?} else {
    /*private static final ResourceLocation TEX_SOBER_TABS =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/container/creative_inventory/tabs.png");
    *///?}
    public static final ResourceLocation SPRITE_GROUP_CARD = TabAssembler.id("group_card");
    public static final ResourceLocation SPRITE_TAB_FRAME = TabAssembler.id("tab_frame");
    public static final ResourceLocation SPRITE_TAB_TILE = TabAssembler.id("tab_tile");
    public static final ResourceLocation SPRITE_TAB_TILE_HOVERED = TabAssembler.id("tab_tile_hovered");
    public static final ResourceLocation SPRITE_CUSTOM_TAB_TILE = TabAssembler.id("custom_tab_tile");
    public static final ResourceLocation SPRITE_CUSTOM_TAB_TILE_HOVERED = TabAssembler.id("custom_tab_tile_hovered");
    public static final ResourceLocation SPRITE_CUSTOM_TAB_TILE_SELECTED = TabAssembler.id("custom_tab_tile_selected");
    public static final ResourceLocation SPRITE_MASCOT = TabAssembler.id("mascot");
    public static final ResourceLocation SPRITE_PICKER_GROUP_FOLDER = TabAssembler.id("picker_group_folder");
    public static final ResourceLocation SPRITE_GROUP_BACK_ARROW = TabAssembler.id("group_back_arrow");

    public static final ImGuiIcon ICON_MOVE = ImGuiIcon.of(TabAssembler.id("icon_move"));
    public static final ImGuiIcon ICON_EDIT = ImGuiIcon.PEN;
    public static final ImGuiIcon ICON_TRASH = ImGuiIcon.of(TabAssembler.id("icon_trash"));
    public static final ImGuiIcon ICON_SETTINGS = ImGuiIcon.of(TabAssembler.id("icon_settings"));

    public static final int POPUP_SHADE = 0xC8000000;
    public static final int LIGHT_TEXT = 0xFFFFFF;
    public static final int MUTED_TEXT = 0xAAAAAA;
    public static final int DARK_TEXT = 0x3F3F3F;

    public static final int BACKDROP_FLAGS = ImGuiWindowFlags.NoInputs | ImGuiWindowFlags.NoNav
            | ImGuiWindowFlags.NoBringToFrontOnFocus | ImGuiWindowFlags.NoFocusOnAppearing;

    public interface Backdrop {
        void renderImGuiBackdrop();
    }

    private TabImGui() {
    }

    public static int colorU32(int argb) {
        int a = argb >>> 24 & 0xFF;
        int r = argb >>> 16 & 0xFF;
        int g = argb >>> 8 & 0xFF;
        int b = argb & 0xFF;
        return a << 24 | b << 16 | g << 8 | r;
    }

    public static int colorU32(int rgb, float alpha) {
        int a = Math.round(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
        int r = rgb >>> 16 & 0xFF;
        int g = rgb >>> 8 & 0xFF;
        int b = rgb & 0xFF;
        return a << 24 | b << 16 | g << 8 | r;
    }

    public static void drawGroupPreview(ImDrawList drawList, float x, float y, float size, int colorRgb, ItemStack icon, float unit) {
        drawGroupPreview(drawList, x, y, size, colorRgb, icon, unit, 1.0F);
    }

    public static void drawGroupPreview(ImDrawList drawList, float x, float y, float size, int colorRgb, ItemStack icon, float unit, float alpha) {
        if (alpha <= 0.005F) {
            return;
        }
        int safeColor = TabGroup.clampedTabColor(colorRgb);
        boolean sober = TabGroupManager.get().soberTabsEnabled();
        if (sober) {
            drawSoberTabPreview(drawList, x, y, size, safeColor, alpha);
        } else {
            ImGuiSprite.of(SPRITE_GROUP_PREVIEW)
                    .withColor(safeColor)
                    .withAlpha(alpha)
                    .draw(drawList, x, y, size, size);
        }
        if (!icon.isEmpty()) {
            float iconSize = Math.max(8.0F * unit, (float) Math.floor(size * 0.62F / unit) * unit);
            float ix = x + (size - iconSize) * 0.5F;
            float iy = y + (size - iconSize) * 0.5F + (sober ? 0.0F : unit);
            ImGuiItems.draw(drawList, icon, ix, iy, iconSize);
        }
    }

    private static void drawSoberTabPreview(ImDrawList drawList, float x, float y, float size, int colorRgb, float alpha) {
        //? if >=1.20.2 {
        drawList.pushClipRect(x, y, x + size, y + size, true);
        ImGuiSprite.of(SPRITE_SOBER_TAB_PREVIEW)
                .withColor(colorRgb)
                .withAlpha(alpha)
                .draw(drawList, x, y, size, size * (32.0F / 26.0F));
        drawList.popClipRect();
        //?} else {
        /*ImGuiTexture tex = ImGuiTextures.of(TEX_SOBER_TABS);
        float du = tex.u1() - tex.u0();
        float dv = tex.v1() - tex.v0();
        drawList.addImage(tex.textureId(),
                x, y, x + size, y + size,
                tex.u0() + du * 26.0F / 256.0F,
                tex.v0() + dv * 32.0F / 256.0F,
                tex.u0() + du * 52.0F / 256.0F,
                tex.v0() + dv * 58.0F / 256.0F,
                colorU32(colorRgb, alpha));
        *///?}
    }

    /**
     * Where the shade behind a popup window goes in the window order.
     */
    public enum VeilOrder {
        KEEP,
        BRING_TO_FRONT
    }

    public static void renderBackdrop(@Nullable Screen parent, int veilDepth, VeilOrder veilOrder) {
        if (parent instanceof Backdrop backdrop) {
            backdrop.renderImGuiBackdrop();
        }
        float width = ImGui.getIO().getDisplaySizeX();
        float height = ImGui.getIO().getDisplaySizeY();
        ImGui.setNextWindowPos(0.0F, 0.0F);
        ImGui.setNextWindowSize(width, height);
        if (veilOrder == VeilOrder.BRING_TO_FRONT) {
            ImGui.setNextWindowFocus();
        }
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0.0F, 0.0F);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 0.0F);
        int flags = ImGuiWindowFlags.NoDecoration | ImGuiWindowFlags.NoInputs | ImGuiWindowFlags.NoNav
                | ImGuiWindowFlags.NoBackground | ImGuiWindowFlags.NoSavedSettings | ImGuiWindowFlags.NoMove;
        if (veilOrder == VeilOrder.KEEP) {
            flags |= ImGuiWindowFlags.NoFocusOnAppearing | ImGuiWindowFlags.NoBringToFrontOnFocus;
        }
        if (ImGui.begin("##tab_assembler_veil_" + veilDepth, flags)) {
            ImGui.getWindowDrawList().addRectFilled(0.0F, 0.0F, width, height, colorU32(POPUP_SHADE));
        }
        ImGui.end();
        ImGui.popStyleVar(2);
    }

    // Returns: 0 = confirm pressed, 1 = cancel pressed, -1 = open no click, -2 = not open
    public static int confirmPopup(String id, Component message, Component confirmLabel, Component cancelLabel) {
        float unit = ImGuiScaling.guiPixel();
        float popupW = 220.0F * unit;
        float pad = 8.0F * unit;
        float gap = 4.0F * unit;
        float innerW = popupW - pad * 2.0F;

        ImGui.setNextWindowPos(ImGui.getIO().getDisplaySizeX() * 0.5F, ImGui.getIO().getDisplaySizeY() * 0.5F,
                ImGuiCond.Always, 0.5F, 0.5F);
        ImGui.setNextWindowSizeConstraints(popupW, 0.0F, popupW, Float.MAX_VALUE);
        ImGui.pushStyleColor(ImGuiCol.ModalWindowDimBg, colorU32(POPUP_SHADE));
        ImGui.pushStyleColor(ImGuiCol.Text, colorU32(0xFFFFFFFF));
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, pad, pad);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, gap, pad);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 0.0F);

        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings | ImGuiWindowFlags.NoBackground
                | ImGuiWindowFlags.AlwaysAutoResize;
        if (!ImGui.beginPopupModal(id, flags)) {
            ImGui.popStyleVar(3);
            ImGui.popStyleColor(2);
            return -2;
        }

        ImDrawList drawList = ImGui.getWindowDrawList();
        drawList.pushClipRectFullScreen();
        ImGuiPanel.MENU.draw(drawList, ImGui.getWindowPosX(), ImGui.getWindowPosY(),
                ImGui.getWindowWidth(), ImGui.getWindowHeight());
        drawList.popClipRect();

        ImGuiText text = ImGuiText.of(message).withColor(LIGHT_TEXT).wrapped(innerW).centered().withLineHeight(10.0F);
        ImGui.setCursorPosX(pad + Math.max(0.0F, (innerW - text.width()) * 0.5F));
        text.submit();

        int pressed = -1;
        float buttonW = (float) Math.floor((innerW - gap) * 0.5F);
        float buttonH = 18.0F * unit;

        if (ImGuiButton.of(cancelLabel)
                .withStyle(ImGuiButtonStyle.NORMAL)
                .withSize(buttonW, buttonH)
                .withId("popup_cancel")
                .submit()) {
            pressed = 1;
        }
        ImGui.sameLine(0.0F, gap);
        if (ImGuiButton.of(confirmLabel)
                .withStyle(ImGuiButtonStyle.DANGER)
                .withSize(buttonW, buttonH)
                .withId("popup_confirm")
                .submit()) {
            pressed = 0;
        }

        if (pressed >= 0) {
            ImGui.closeCurrentPopup();
        }
        ImGui.endPopup();
        ImGui.popStyleVar(3);
        ImGui.popStyleColor(2);
        return pressed;
    }
}
