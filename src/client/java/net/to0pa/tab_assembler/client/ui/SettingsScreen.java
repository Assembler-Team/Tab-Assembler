package net.to0pa.tab_assembler.client.ui;

import com.macuguita.assembler_core.client.api.ImGuiScaling;
import com.macuguita.assembler_core.client.api.ImGuiScreen;
import com.macuguita.assembler_core.client.api.theme.ImGuiTheme;
import com.macuguita.assembler_core.client.api.widget.ImGuiButton;
import com.macuguita.assembler_core.client.api.widget.ImGuiButtonStyle;
import com.macuguita.assembler_core.client.api.widget.ImGuiPanel;
import com.macuguita.assembler_core.client.api.widget.ImGuiWidgets;
import imgui.ImGui;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import org.jspecify.annotations.Nullable;

public final class SettingsScreen extends ImGuiScreen implements TabImGui.Backdrop {
    private final Screen parent;
    private final ImBoolean disableAnimations;
    private boolean focusRequested = true;
    private @Nullable Runnable pendingAction;

    public SettingsScreen(Screen parent) {
        super(Component.translatable("tab_assembler.settings.title"));
        this.parent = parent;
        this.disableAnimations = new ImBoolean(TabGroupManager.get().isDisableAnimations());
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
        TabImGui.renderBackdrop(parent, 1, false);
        renderWindow(true);
    }

    @Override
    public void renderImGui() {
        TabImGui.renderBackdrop(parent, 1, focusRequested);
        renderWindow(false);
        if (pendingAction != null) {
            Runnable action = pendingAction;
            pendingAction = null;
            action.run();
        }
    }

    private void renderWindow(boolean backdropOnly) {
        float unit = ImGuiScaling.guiPixel();
        float pad = 8.0F * unit;
        float winW = 220.0F * unit;
        float innerW = winW - pad * 2.0F;

        ImGui.setNextWindowPos(ImGui.getIO().getDisplaySizeX() * 0.5F, ImGui.getIO().getDisplaySizeY() * 0.5F,
                ImGuiCond.Always, 0.5F, 0.5F);
        ImGui.setNextWindowSizeConstraints(winW, 0.0F, winW, Float.MAX_VALUE);
        if (!backdropOnly && focusRequested) {
            ImGui.setNextWindowFocus();
            focusRequested = false;
        }

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, pad, pad);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 4.0F * unit, 6.0F * unit);

        int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoSavedSettings
                | ImGuiWindowFlags.AlwaysAutoResize;
        if (backdropOnly) {
            flags |= TabImGui.BACKDROP_FLAGS;
        }

        if (ImGuiPanel.LIGHT.begin("##tab_assembler_settings", flags)) {
            ImGuiWidgets.title(title);
            ImGuiWidgets.separator();

            if (ImGuiWidgets.toggle(Component.translatable("tab_assembler.settings.disable_animations"),
                    disableAnimations) && !backdropOnly) {
                TabGroupManager.get().setDisableAnimations(disableAnimations.get());
            }

            ImGui.dummy(0.0F, 4.0F * unit);

            float btnW = 64.0F * unit;
            float btnH = 18.0F * unit;
            ImGui.setCursorPosX(pad + Math.max(0.0F, innerW - btnW));
            if (ImGuiButton.of(Component.translatable("tab_assembler.settings.done"))
                    .withStyle(ImGuiButtonStyle.PRIMARY)
                    .withSize(btnW, btnH)
                    .withId("settings_done")
                    .submit() && !backdropOnly) {
                pendingAction = this::onClose;
            }
        }
        ImGuiPanel.LIGHT.end();
        ImGui.popStyleVar(2);
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }
}
