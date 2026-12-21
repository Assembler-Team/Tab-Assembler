package net.to0pa.tab_assembler.client.ui;

import com.macuguita.assembler_core.client.api.ImGuiScaling;
import com.macuguita.assembler_core.client.api.ImGuiScreen;
import com.macuguita.assembler_core.client.api.anim.SmoothScroll;
import com.macuguita.assembler_core.client.api.render.ImGuiItems;
import com.macuguita.assembler_core.client.api.render.ImGuiSprite;
import com.macuguita.assembler_core.client.api.theme.ImGuiTheme;
import com.macuguita.assembler_core.client.api.widget.ImGuiButton;
import com.macuguita.assembler_core.client.api.widget.ImGuiPanel;
import com.macuguita.assembler_core.client.api.widget.ImGuiWidgets;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImGuiListClipper;
import imgui.callback.ImListClipperCallback;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiMouseButton;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImString;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.to0pa.tab_assembler.client.data.RegistryCompat;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public final class ItemPickerScreen extends ImGuiScreen {
    private static final ResourceLocation SPRITE_ITEM_SLOT = ResourceLocation.fromNamespaceAndPath("assembler_core", "item_slot");
    private static final int COLS = 10;
    private static final float SLOT_SIZE = 18.0F;
    private static final float GRID_H = 144.0F;

    private final Screen parent;
    private final Consumer<ResourceLocation> onPick;
    private final List<Entry> allItems = new ArrayList<>();
    private final List<Entry> filtered = new ArrayList<>();
    private final ImString search = new ImString(128);
    private final SmoothScroll scroll = SmoothScroll.create();
    private String lastQuery = "";
    private boolean firstFrame = true;
    private @Nullable Runnable pendingAction;

    private record Entry(ResourceLocation id, ItemStack stack, String searchText) {
    }

    public ItemPickerScreen(Screen parent, Consumer<ResourceLocation> onPick) {
        super(Component.translatable("tab_assembler.item_picker.title"));
        this.parent = parent;
        this.onPick = onPick;
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) {
                continue;
            }
            ResourceLocation id = RegistryCompat.getItemId(item);
            ItemStack stack = new ItemStack(item);
            String text = (stack.getHoverName().getString() + " " + id).toLowerCase(Locale.ROOT);
            allItems.add(new Entry(id, stack, text));
        }
        rebuildFilter();
    }

    private void rebuildFilter() {
        String query = search.get().trim().toLowerCase(Locale.ROOT);
        lastQuery = query;
        filtered.clear();
        if (query.isEmpty()) {
            filtered.addAll(allItems);
        } else {
            for (Entry entry : allItems) {
                if (entry.searchText().contains(query)) {
                    filtered.add(entry);
                }
            }
        }
        scroll.reset();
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
    public void renderImGui() {
        TabImGui.renderBackdrop(parent, 2, firstFrame);

        float unit = ImGuiScaling.guiPixel();
        float pad = 8.0F * unit;
        float slotPx = SLOT_SIZE * unit;
        float scrollbarW = Math.max(8.0F * unit, ImGui.getStyle().getScrollbarSize());
        float gridW = COLS * slotPx + scrollbarW + 2.0F * unit;
        float gridH = GRID_H * unit;

        ImGui.setNextWindowPos(ImGui.getIO().getDisplaySizeX() * 0.5F, ImGui.getIO().getDisplaySizeY() * 0.5F,
                ImGuiCond.Always, 0.5F, 0.5F);
        if (firstFrame) {
            ImGui.setNextWindowFocus();
        }

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, pad, pad);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 4.0F * unit, 4.0F * unit);
        int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoSavedSettings
                | ImGuiWindowFlags.AlwaysAutoResize;

        if (ImGuiPanel.LIGHT.begin("##tab_item_picker", flags)) {
            ImGuiWidgets.title(title);

            ImGui.setNextItemWidth(gridW);
            ImGuiWidgets.textField("##item_search",
                    Component.translatable("tab_assembler.item_picker.search").getString(), search);
            if (!search.get().trim().toLowerCase(Locale.ROOT).equals(lastQuery)) {
                rebuildFilter();
            }

            // Borderless transparent child region with zero inner padding so all 10 columns sit flush
            ImGui.pushStyleColor(ImGuiCol.ChildBg, 0);
            ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0.0F, 0.0F);
            ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 0.0F, 0.0F);
            if (ImGui.beginChild("##item_grid", gridW, gridH, false, ImGuiWindowFlags.NoScrollWithMouse)) {
                scroll.apply();
                int total = filtered.size();
                int rows = (total + COLS - 1) / COLS;
                ImGuiSprite slotSprite = ImGuiSprite.of(SPRITE_ITEM_SLOT);
                ImDrawList drawList = ImGui.getWindowDrawList();

                ImGuiListClipper.forEach(rows, Math.round(slotPx), new ImListClipperCallback() {
                    @Override
                    public void accept(int row) {
                        float rowX = ImGui.getCursorScreenPosX();
                        float rowY = ImGui.getCursorScreenPosY();
                        ImGui.dummy(COLS * slotPx, slotPx);
                        for (int col = 0; col < COLS; col++) {
                            int idx = row * COLS + col;
                            float sx = rowX + col * slotPx;
                            if (idx >= total) {
                                slotSprite.draw(drawList, sx, rowY, slotPx, slotPx);
                                continue;
                            }
                            Entry entry = filtered.get(idx);
                            ImGui.setCursorScreenPos(sx, rowY);
                            ImGui.pushID(idx);
                            boolean clicked = ImGui.invisibleButton("##slot", slotPx, slotPx);
                            boolean hovered = ImGui.isItemHovered();

                            slotSprite.draw(drawList, sx, rowY, slotPx, slotPx);
                            ImGuiItems.draw(drawList, entry.stack(), sx + unit, rowY + unit, 16.0F * unit);
                            if (hovered) {
                                drawList.addRectFilled(sx + unit, rowY + unit, sx + slotPx - unit, rowY + slotPx - unit,
                                        TabImGui.colorU32(0x60FFFFFF));
                                ImGuiItems.tooltip(entry.stack());
                            }
                            if (clicked) {
                                ResourceLocation pickedId = entry.id();
                                pendingAction = () -> {
                                    onPick.accept(pickedId);
                                    onClose();
                                };
                            }
                            ImGui.popID();
                        }
                        ImGui.setCursorScreenPos(rowX, rowY + slotPx);
                    }
                });
            }
            ImGui.endChild();
            ImGui.popStyleVar(2);
            ImGui.popStyleColor();

            float cancelW = 60.0F * unit;
            ImGui.setCursorPosX(pad + Math.max(0.0F, gridW - cancelW));
            if (ImGuiButton.of(Component.translatable("tab_assembler.editor.cancel"))
                    .withSize(cancelW, 18.0F * unit)
                    .withId("picker_cancel")
                    .submit()) {
                pendingAction = this::onClose;
            }

            float wx = ImGui.getWindowPosX();
            float wy = ImGui.getWindowPosY();
            float ww = ImGui.getWindowWidth();
            float wh = ImGui.getWindowHeight();
            if (!firstFrame && ImGui.isMouseClicked(ImGuiMouseButton.Left)
                    && !ImGui.isMouseHoveringRect(wx, wy, wx + ww, wy + wh)) {
                pendingAction = this::onClose;
            }
        }
        ImGuiPanel.LIGHT.end();
        ImGui.popStyleVar(2);
        firstFrame = false;

        if (pendingAction != null) {
            Runnable action = pendingAction;
            pendingAction = null;
            action.run();
        }
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }
}
