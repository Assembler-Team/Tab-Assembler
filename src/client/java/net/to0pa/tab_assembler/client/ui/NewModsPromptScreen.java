package net.to0pa.tab_assembler.client.ui;

import com.macuguita.assembler_core.client.api.ImGuiScaling;
import com.macuguita.assembler_core.client.api.ImGuiScreen;
import com.macuguita.assembler_core.client.api.render.ImGuiSprite;
import com.macuguita.assembler_core.client.api.render.ImGuiText;
import com.macuguita.assembler_core.client.api.theme.ImGuiTheme;
import com.macuguita.assembler_core.client.api.widget.ImGuiButton;
import com.macuguita.assembler_core.client.api.widget.ImGuiButtonStyle;
import com.macuguita.assembler_core.client.api.widget.ImGuiPanel;
import com.macuguita.assembler_core.client.api.widget.ImGuiWidgets;
import com.macuguita.imgui.ImDrawList;
import com.macuguita.imgui.ImGui;
import com.macuguita.imgui.flag.ImGuiCond;
import com.macuguita.imgui.flag.ImGuiStyleVar;
import com.macuguita.imgui.flag.ImGuiWindowFlags;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.to0pa.tab_assembler.client.creative.CreativeTabBarController;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import org.jspecify.annotations.Nullable;

public final class NewModsPromptScreen extends ImGuiScreen {
    private final Screen parent;
    private final int newModCount;
    private boolean focusRequested = true;
    private boolean handled;
    private @Nullable Runnable pendingAction;

    public NewModsPromptScreen(Screen parent) {
        super(titleForCount(TabGroupManager.get().pendingNewModCount()));
        this.parent = parent;
        this.newModCount = Math.max(1, TabGroupManager.get().pendingNewModCount());
    }

    private static Component titleForCount(int count) {
        return count <= 1
                ? Component.translatable("tab_assembler.new_mods.title_one")
                : Component.translatable("tab_assembler.new_mods.title");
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
        TabImGui.renderBackdrop(parent, 1,
                focusRequested ? TabImGui.VeilOrder.BRING_TO_FRONT : TabImGui.VeilOrder.KEEP);

        float unit = ImGuiScaling.guiPixel();
        float pad = 8.0F * unit;
        float gap = 6.0F * unit;
        float displayW = ImGui.getIO().getDisplaySizeX();
        float winW = Math.min(displayW - 16.0F * unit, 250.0F * unit);
        float innerW = winW - pad * 2.0F;

        ImGui.setNextWindowPos(displayW * 0.5F, ImGui.getIO().getDisplaySizeY() * 0.5F,
                ImGuiCond.Always, 0.5F, 0.5F);
        ImGui.setNextWindowSizeConstraints(winW, 0.0F, winW, Float.MAX_VALUE);
        if (focusRequested) {
            ImGui.setNextWindowFocus();
            focusRequested = false;
        }

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, pad, pad);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, gap, 6.0F * unit);

        int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoSavedSettings
                | ImGuiWindowFlags.AlwaysAutoResize;

        if (ImGuiPanel.LIGHT.begin("##tab_assembler_new_mods", flags)) {
            ImDrawList drawList = ImGui.getWindowDrawList();
            float headerX = ImGui.getCursorScreenPosX();
            float headerY = ImGui.getCursorScreenPosY();
            float mascotSize = 14.0F * unit;
            ImGuiSprite.of(TabImGui.SPRITE_MASCOT)
                    .draw(drawList, headerX, headerY, mascotSize, mascotSize);
            ImGuiText titleText = ImGuiText.of(title).withColor(TabImGui.DARK_TEXT);
            titleText.draw(drawList, headerX + mascotSize + 5.0F * unit,
                    headerY + (mascotSize - titleText.height()) * 0.5F);
            ImGui.dummy(innerW, mascotSize);

            ImGuiWidgets.separator();

            Component body = newModCount <= 1
                    ? Component.translatable("tab_assembler.new_mods.message_one")
                    : Component.translatable("tab_assembler.new_mods.message", newModCount);
            ImGuiText bodyText = ImGuiText.of(body)
                    .withColor(TabImGui.DARK_TEXT)
                    .wrapped(innerW)
                    .withLineHeight(10.0F);
            bodyText.submit();

            ImGuiWidgets.separator();

            float btnW = (float) Math.floor((innerW - gap) * 0.5F);
            float btnH = 18.0F * unit;

            if (ImGuiButton.of(Component.translatable("tab_assembler.new_mods.no"))
                    .withStyle(ImGuiButtonStyle.NORMAL)
                    .withSize(btnW, btnH)
                    .withId("new_mods_no")
                    .submit()) {
                pendingAction = this::putInMiscAndClose;
            }
            ImGui.sameLine(0.0F, gap);
            if (ImGuiButton.of(Component.translatable("tab_assembler.new_mods.yes"))
                    .withStyle(ImGuiButtonStyle.PRIMARY)
                    .withSize(btnW, btnH)
                    .withId("new_mods_yes")
                    .submit()) {
                pendingAction = this::autoSortAndClose;
            }
        }
        ImGuiPanel.LIGHT.end();
        ImGui.popStyleVar(2);

        if (pendingAction != null) {
            Runnable action = pendingAction;
            pendingAction = null;
            action.run();
        }
    }

    private void autoSortAndClose() {
        if (handled) {
            return;
        }
        handled = true;
        TabGroupManager.get().autoSortPendingNewModsAsync(CreativeTabBarController::activatePendingNewModCallouts);
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    private void putInMiscAndClose() {
        if (handled) {
            return;
        }
        handled = true;
        TabGroupManager.get().putPendingNewModsInMisc();
        CreativeTabBarController.activatePendingNewModCallouts();
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public void onClose() {
        putInMiscAndClose();
    }
}
