package net.to0pa.tab_assembler.client.ui;

import com.macuguita.assembler_core.client.api.ImGuiScaling;
import com.macuguita.assembler_core.client.api.ImGuiScreen;
import com.macuguita.assembler_core.client.api.picker.ImGuiPickerScreen;
import com.macuguita.assembler_core.client.api.picker.ItemPickerScreen;
import com.macuguita.assembler_core.client.api.render.ImGuiSprite;
import com.macuguita.assembler_core.client.api.render.ImGuiText;
import com.macuguita.assembler_core.client.api.render.ImGuiTexture;
import com.macuguita.assembler_core.client.api.render.ImGuiTextures;
import com.macuguita.assembler_core.client.api.theme.ImGuiTheme;
import com.macuguita.assembler_core.client.api.widget.ImGuiButton;
import com.macuguita.assembler_core.client.api.widget.ImGuiButtonStyle;
import com.macuguita.assembler_core.client.api.widget.ImGuiPanel;
import com.macuguita.assembler_core.client.api.widget.ImGuiWidgets;
import com.macuguita.imgui.ImDrawList;
import com.macuguita.imgui.ImGui;
import com.macuguita.imgui.flag.ImGuiCond;
import com.macuguita.imgui.flag.ImGuiMouseButton;
import com.macuguita.imgui.flag.ImGuiStyleVar;
import com.macuguita.imgui.flag.ImGuiWindowFlags;
import com.macuguita.imgui.type.ImString;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.to0pa.tab_assembler.TabAssembler;
import net.to0pa.tab_assembler.client.data.RegistryCompat;
import net.to0pa.tab_assembler.client.data.TabGroup;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public final class GroupEditScreen extends ImGuiScreen implements TabImGui.Backdrop, ImGuiPickerScreen.Backdrop {
    private static final ResourceLocation COLOR_PICKER_TEX = TabAssembler.id("textures/gui/ui/color_picker.png");
    private static final ResourceLocation COLOR_SELECTORS_TEX = TabAssembler.id("textures/gui/ui/color_selectors.png");

    // Source geometry of NPC Assembler's color_picker.png (158x175) & color_selectors.png (10x19)
    private static final int PICKER_TEX_W = 158;
    private static final int PICKER_TEX_H = 175;
    private static final int WELL_U0 = 6;
    private static final int WELL_V0 = 14;
    private static final int WELL_W = 146; // u=6..152 (SV well + Hue well + arrow room, without outer window border)
    private static final int WELL_H = 119; // v=14..133

    // Offsets relative to the cropped well region (WELL_U0, WELL_V0)
    private static final int SQUARE_REL_X = 10 - WELL_U0;
    private static final int SQUARE_REL_Y = 17 - WELL_V0;
    private static final int SQUARE_SIZE = 112;
    private static final int BAR_REL_X = 132 - WELL_U0;
    private static final int BAR_REL_Y = 17 - WELL_V0;
    private static final int BAR_W = 12;
    private static final int BAR_H = 112;
    private static final int ARROW_REL_X = 145 - WELL_U0;
    private static final int ARROW_W = 8;

    private static final int SELECTORS_W = 10;
    private static final int SELECTORS_H = 19;
    private static final int RING_SIZE = 4;
    private static final int RING_BLACK_V = 1;
    private static final int RING_WHITE_V = 6;
    private static final int ARROW_U = 1;
    private static final int ARROW_V = 13;
    private static final int ARROW_H = 5;

    private static final int HISTORY_SIZE = 12;
    private static final int HISTORY_PITCH = 15;
    private static final int FIELD_H = 16;

    private static final float LEFT_COL_W = 144.0F;
    private static final float COL_GAP = 10.0F;
    private static final float RIGHT_COL_W = 150.0F;

    private final Screen parent;
    private final TabGroup target;
    private final int oldColor;
    private final ImString nameField = new ImString(64);
    private final ImString hexField = new ImString(7);
    private ResourceLocation selectedIcon;
    private float hue;
    private float saturation;
    private float brightness;
    private boolean draggingSquare;
    private boolean draggingHue;
    private boolean focusRequested = true;
    private @Nullable Runnable pendingAction;

    public GroupEditScreen(Screen parent, TabGroup target) {
        super(Component.translatable("tab_assembler.group_edit.title"));
        this.parent = parent;
        this.target = target;
        this.oldColor = target.color() & 0xFFFFFF;
        this.nameField.set(target.name());
        this.selectedIcon = target.iconItem();
        setFromRgb(this.oldColor);
        syncHex();
    }

    @Override
    public ImGuiTheme theme() {
        return TabImGui.THEME;
    }

    @Override
    public boolean drawsBackground() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderImGuiBackdrop() {
        TabImGui.renderBackdrop(parent, 1, TabImGui.VeilOrder.KEEP);
        renderWindow(RenderPass.BACKDROP);
    }

    @Override
    public void renderImGui() {
        TabImGui.renderBackdrop(parent, 1,
                focusRequested ? TabImGui.VeilOrder.BRING_TO_FRONT : TabImGui.VeilOrder.KEEP);
        renderWindow(RenderPass.INTERACTIVE);
        if (pendingAction != null) {
            Runnable action = pendingAction;
            pendingAction = null;
            action.run();
        }
    }

    private void renderWindow(RenderPass pass) {
        float unit = ImGuiScaling.guiPixel();
        float pad = 8.0F * unit;
        float leftW = LEFT_COL_W * unit;
        float colGap = COL_GAP * unit;
        float rightW = RIGHT_COL_W * unit;
        float totalW = leftW + colGap + rightW;

        ImGui.setNextWindowPos(ImGui.getIO().getDisplaySizeX() * 0.5F, ImGui.getIO().getDisplaySizeY() * 0.5F,
                ImGuiCond.Always, 0.5F, 0.5F);
        if (pass.isInteractive() && focusRequested) {
            ImGui.setNextWindowFocus();
            focusRequested = false;
        }

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, pad, pad);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 4.0F * unit, 5.0F * unit);

        int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoSavedSettings
                | ImGuiWindowFlags.AlwaysAutoResize;
        if (pass.isBackdrop()) {
            flags |= TabImGui.BACKDROP_FLAGS;
        }

        if (ImGuiPanel.LIGHT.begin("##tab_group_edit", flags)) {
            ImDrawList drawList = ImGui.getWindowDrawList();
            ImGuiWidgets.title(title);

            float colsStartX = ImGui.getCursorScreenPosX();
            float colsStartY = ImGui.getCursorScreenPosY();

            // --- Left column: Preview, Name, Icon ---
            float leftEndY = renderLeftColumn(drawList, colsStartX, colsStartY, leftW, unit, pass);

            // --- Right column: Integrated NPC Assembler Color Picker ---
            float rightX = colsStartX + leftW + colGap;
            float rightEndY = renderColorColumn(drawList, rightX, colsStartY, rightW, unit, pass);

            // --- Bottom buttons across full width ---
            float bottomY = Math.max(leftEndY, rightEndY) + 6.0F * unit;
            ImGui.setCursorScreenPos(colsStartX, bottomY);
            float gap = 4.0F * unit;
            float btnW = (float) Math.floor((totalW - gap) * 0.5F);
            float btnH = 18.0F * unit;
            if (ImGuiButton.of(Component.translatable("tab_assembler.editor.cancel"))
                    .withStyle(ImGuiButtonStyle.NORMAL)
                    .withSize(btnW, btnH)
                    .withId("edit_cancel")
                    .submit() && pass.isInteractive()) {
                pendingAction = this::onClose;
            }
            ImGui.sameLine(0.0F, gap);
            if (ImGuiButton.of(Component.translatable("tab_assembler.group_edit.done"))
                    .withStyle(ImGuiButtonStyle.PRIMARY)
                    .withSize(btnW, btnH)
                    .withId("edit_done")
                    .submit() && pass.isInteractive()) {
                pendingAction = () -> {
                    applyChanges();
                    onClose();
                };
            }
        }
        ImGuiPanel.LIGHT.end();
        ImGui.popStyleVar(2);
    }

    private float renderLeftColumn(ImDrawList drawList, float x, float y, float width, float unit, RenderPass pass) {
        float curY = y;

        // Live preview card
        float previewH = 38.0F * unit;
        ImGui.setCursorScreenPos(x, curY);
        ImGui.dummy(width, previewH);
        ImGuiSprite.of(TabImGui.SPRITE_GROUP_CARD).draw(drawList, x, curY, width, previewH);
        ItemStack iconStack = RegistryCompat.resolveItemStack(selectedIcon);
        TabImGui.drawGroupPreview(drawList, x + 6.0F * unit, curY + 6.0F * unit, 26.0F * unit, rgb(), iconStack, unit);
        String previewName = nameField.get().isBlank() ? target.id() : nameField.get();
        float nameX = x + 38.0F * unit;
        float nameW = Math.max(1.0F, (x + width - 6.0F * unit) - nameX);
        ImGuiText.of(Component.literal(previewName))
                .withColor(TabImGui.LIGHT_TEXT)
                .scrolling(nameW)
                .draw(drawList, nameX, curY + 14.0F * unit);
        curY += previewH + 8.0F * unit;

        // Name field
        ImGuiText.of(Component.translatable("tab_assembler.group_edit.name")).withColor(TabImGui.DARK_TEXT)
                .draw(drawList, x, curY);
        curY += 12.0F * unit;
        ImGui.setCursorScreenPos(x, curY);
        ImGui.setNextItemWidth(width);
        ImGuiWidgets.textField("##group_name_input",
                Component.translatable("tab_assembler.group_edit.name_hint").getString(), nameField);
        curY += 22.0F * unit;

        // Icon picker row
        ImGuiText.of(Component.translatable("tab_assembler.group_edit.icon")).withColor(TabImGui.DARK_TEXT)
                .draw(drawList, x, curY);
        curY += 12.0F * unit;
        ImGui.setCursorScreenPos(x, curY);
        if (ImGuiWidgets.itemSlot("##group_icon_slot", iconStack) && pass.isInteractive()) {
            openItemPicker();
        }
        if (pass.isInteractive() && ImGui.isItemHovered()) {
            ImGuiWidgets.tooltip(Component.translatable("tab_assembler.group_edit.pick_icon"), iconStack.getHoverName());
        }
        ImGui.setCursorScreenPos(x + 22.0F * unit, curY);
        if (ImGuiButton.of(Component.translatable("tab_assembler.group_edit.pick_icon"))
                .withSize(width - 22.0F * unit, 18.0F * unit)
                .withId("pick_icon_btn")
                .submit() && pass.isInteractive()) {
            openItemPicker();
        }
        curY += 22.0F * unit;

        return curY;
    }

    private float renderColorColumn(ImDrawList drawList, float x, float y, float width, float unit, RenderPass pass) {
        // Section label
        ImGuiText.of(Component.translatable("tab_assembler.group_edit.color")).withColor(TabImGui.DARK_TEXT)
                .draw(drawList, x, y);
        float wellY = y + 11.0F * unit;

        // Draw cropped recessed SV + Hue wells from NPC Assembler's color_picker.png (1:1 GUI pixels)
        ImGuiTexture pickerTex = ImGuiTextures.of(COLOR_PICKER_TEX);
        float pdu = pickerTex.u1() - pickerTex.u0();
        float pdv = pickerTex.v1() - pickerTex.v0();
        drawList.addImage(pickerTex.textureId(),
                x, wellY,
                x + WELL_W * unit, wellY + WELL_H * unit,
                pickerTex.u0() + pdu * WELL_U0 / PICKER_TEX_W,
                pickerTex.v0() + pdv * WELL_V0 / PICKER_TEX_H,
                pickerTex.u0() + pdu * (WELL_U0 + WELL_W) / PICKER_TEX_W,
                pickerTex.v0() + pdv * (WELL_V0 + WELL_H) / PICKER_TEX_H);

        // SV square
        float sqX = x + SQUARE_REL_X * unit;
        float sqY = wellY + SQUARE_REL_Y * unit;
        float sqPx = SQUARE_SIZE * unit;
        ImGui.setCursorScreenPos(sqX, sqY);
        ImGui.invisibleButton("##sv_square", sqPx, sqPx);
        if (pass.isInteractive()) {
            if (ImGui.isItemActive() || (ImGui.isItemHovered() && ImGui.isMouseClicked(ImGuiMouseButton.Left))) {
                draggingSquare = true;
            }
            if (draggingSquare) {
                if (ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                    saturation = Mth.clamp((ImGui.getMousePosX() - sqX) / unit / (SQUARE_SIZE - 1), 0.0F, 1.0F);
                    brightness = 1.0F - Mth.clamp((ImGui.getMousePosY() - sqY) / unit / (SQUARE_SIZE - 1), 0.0F, 1.0F);
                    syncHex();
                } else {
                    draggingSquare = false;
                }
            }
        }

        int pureHue = Mth.hsvToRgb(hue, 1.0F, 1.0F) & 0xFFFFFF;
        drawList.addRectFilledMultiColor(sqX, sqY, sqX + sqPx, sqY + sqPx,
                TabImGui.colorU32(0xFFFFFFFF), TabImGui.colorU32(0xFF000000 | pureHue),
                TabImGui.colorU32(0xFF000000 | pureHue), TabImGui.colorU32(0xFFFFFFFF));
        drawList.addRectFilledMultiColor(sqX, sqY, sqX + sqPx, sqY + sqPx,
                TabImGui.colorU32(0x00000000), TabImGui.colorU32(0x00000000),
                TabImGui.colorU32(0xFF000000), TabImGui.colorU32(0xFF000000));

        float pointX = sqX + Math.round(saturation * (SQUARE_SIZE - 1)) * unit;
        float pointY = sqY + Math.round((1.0F - brightness) * (SQUARE_SIZE - 1)) * unit;
        drawList.pushClipRect(sqX, sqY, sqX + sqPx, sqY + sqPx, true);
        drawSelector(drawList, pointX - RING_SIZE / 2.0F * unit, pointY - RING_SIZE / 2.0F * unit, unit, 1,
                isLight(rgb()) ? RING_BLACK_V : RING_WHITE_V, RING_SIZE, RING_SIZE);
        drawList.popClipRect();

        // Hue bar + NPC Assembler arrow selector
        float barX = x + BAR_REL_X * unit;
        float barY = wellY + BAR_REL_Y * unit;
        ImGui.setCursorScreenPos(barX, barY - 2.0F * unit);
        ImGui.invisibleButton("##hue_bar", (ARROW_REL_X + ARROW_W - BAR_REL_X + 1) * unit, (BAR_H + 4) * unit);
        if (pass.isInteractive()) {
            if (ImGui.isItemActive() || (ImGui.isItemHovered() && ImGui.isMouseClicked(ImGuiMouseButton.Left))) {
                draggingHue = true;
            }
            if (draggingHue) {
                if (ImGui.isMouseDown(ImGuiMouseButton.Left)) {
                    int row = Mth.clamp(Math.round((ImGui.getMousePosY() - barY) / unit), 0, BAR_H - 1);
                    hue = hueAt(row);
                    syncHex();
                } else {
                    draggingHue = false;
                }
            }
        }
        for (int row = 0; row < BAR_H; row++) {
            drawList.addRectFilled(barX, barY + row * unit, barX + BAR_W * unit, barY + (row + 1) * unit,
                    TabImGui.colorU32(0xFF000000 | Mth.hsvToRgb(hueAt(row), 1.0F, 1.0F)));
        }
        float arrowY = barY + (hueRow() - ARROW_H / 2.0F) * unit;
        drawSelector(drawList, x + ARROW_REL_X * unit, arrowY, unit, ARROW_U, ARROW_V, ARROW_W, ARROW_H);

        // 10-slot Color History strip
        float histY = wellY + WELL_H * unit + 3.0F * unit;
        List<Integer> colors = ColorHistory.colors();
        float hSize = HISTORY_SIZE * unit;
        for (int i = 0; i < ColorHistory.SIZE; i++) {
            float sx = x + i * HISTORY_PITCH * unit;
            boolean hasColor = i < colors.size();
            ImGui.setCursorScreenPos(sx, histY);
            boolean clicked = ImGui.invisibleButton("##hist_" + i, hSize, hSize);
            boolean hovered = pass.isInteractive() && ImGui.isItemHovered();
            int fill = hasColor ? 0xFF000000 | colors.get(i) : 0xFF464646;
            drawList.addRectFilled(sx, histY, sx + hSize, histY + hSize, TabImGui.colorU32(0xFF000000));
            drawList.addRectFilled(sx + unit, histY + unit, sx + hSize - unit, histY + hSize - unit, TabImGui.colorU32(fill));
            if (hasColor && hovered) {
                drawList.addRect(sx, histY, sx + hSize, histY + hSize, TabImGui.colorU32(0xFFFFFFFF), 0.0F, 0, unit);
            }
            if (pass.isInteractive() && hasColor && clicked) {
                setFromRgb(colors.get(i));
                syncHex();
            }
        }

        // Old/New compare swatch + '#' + Hex input
        float barBottomY = histY + hSize + 5.0F * unit;
        float h = FIELD_H * unit;
        float compareW = 34.0F * unit;
        float midX = x + compareW * 0.5F;
        drawList.addRectFilled(x, barBottomY, x + compareW, barBottomY + h, TabImGui.colorU32(0xFF000000));
        drawList.addRectFilled(x + unit, barBottomY + unit, midX, barBottomY + h - unit,
                TabImGui.colorU32(0xFF000000 | oldColor));
        drawList.addRectFilled(midX, barBottomY + unit, x + compareW - unit, barBottomY + h - unit,
                TabImGui.colorU32(0xFF000000 | rgb()));

        ImGuiText.of(Component.literal("#")).withColor(TabImGui.DARK_TEXT)
                .draw(drawList, x + 38.0F * unit, barBottomY + 4.0F * unit);

        float hexX = x + 45.0F * unit;
        ImGui.setCursorScreenPos(hexX, barBottomY);
        ImGui.setNextItemWidth(Math.max(66.0F * unit, x + width - hexX));
        if (ImGuiWidgets.textField("##hex", hexField) && pass.isInteractive()) {
            String raw = hexField.get().replaceAll("[^0-9A-Fa-f]", "");
            if (raw.length() > 6) {
                raw = raw.substring(0, 6);
            }
            if (!raw.equals(hexField.get())) {
                hexField.set(raw);
            }
            if (raw.length() == 6) {
                setFromRgb(Integer.parseInt(raw, 16));
            }
        }

        return barBottomY + h;
    }

    private static void drawSelector(ImDrawList drawList, float x, float y, float unit, int u, int v, int w, int h) {
        ImGuiTexture tex = ImGuiTextures.of(COLOR_SELECTORS_TEX);
        float du = tex.u1() - tex.u0();
        float dv = tex.v1() - tex.v0();
        drawList.addImage(tex.textureId(), x, y, x + w * unit, y + h * unit,
                tex.u0() + du * u / SELECTORS_W, tex.v0() + dv * v / SELECTORS_H,
                tex.u0() + du * (u + w) / SELECTORS_W, tex.v0() + dv * (v + h) / SELECTORS_H);
    }

    private static float hueAt(int row) {
        return Mth.positiveModulo(1.0F - row / (float) (BAR_H - 1), 1.0F);
    }

    private int hueRow() {
        return Math.round((hue == 0.0F ? 0.0F : 1.0F - hue) * (BAR_H - 1));
    }

    private void openItemPicker() {
        pendingAction = () -> {
            if (minecraft != null) {
                focusRequested = true;
                minecraft.setScreen(ItemPickerScreen.items(this, pick -> {
                    if (!pick.stack().isEmpty()) {
                        selectedIcon = RegistryCompat.getItemId(pick.stack().getItem());
                    }
                }));
            }
        };
    }

    private void applyChanges() {
        int picked = rgb();
        ColorHistory.add(picked);
        String trimmed = nameField.get().trim();
        target.setName(trimmed.isEmpty() ? target.id() : trimmed);
        target.setIconItem(selectedIcon);
        target.setColor(picked);
    }

    private int rgb() {
        return Mth.hsvToRgb(hue, saturation, brightness) & 0xFFFFFF;
    }

    private void syncHex() {
        hexField.set(String.format(Locale.ROOT, "%06X", rgb()));
    }

    private void setFromRgb(int color) {
        float red = (color >> 16 & 0xFF) / 255.0F;
        float green = (color >> 8 & 0xFF) / 255.0F;
        float blue = (color & 0xFF) / 255.0F;
        float max = Math.max(red, Math.max(green, blue));
        float min = Math.min(red, Math.min(green, blue));
        float delta = max - min;
        brightness = max;
        saturation = max == 0.0F ? 0.0F : delta / max;
        if (delta == 0.0F) {
            return;
        }
        float sixths;
        if (max == red) {
            sixths = (green - blue) / delta;
        } else if (max == green) {
            sixths = 2.0F + (blue - red) / delta;
        } else {
            sixths = 4.0F + (red - green) / delta;
        }
        hue = Mth.positiveModulo(sixths / 6.0F, 1.0F);
    }

    private static boolean isLight(int color) {
        int red = color >> 16 & 0xFF;
        int green = color >> 8 & 0xFF;
        int blue = color & 0xFF;
        return red * 0.299F + green * 0.587F + blue * 0.114F > 127.5F;
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }
}
