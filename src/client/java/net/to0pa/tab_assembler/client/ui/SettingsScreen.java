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
import com.macuguita.imgui.type.ImBoolean;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.to0pa.tab_assembler.TabAssembler;
import net.to0pa.tab_assembler.client.data.ModFileLocator;
import net.to0pa.tab_assembler.client.data.RecognitionAlgorithm;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import org.jspecify.annotations.Nullable;

public final class SettingsScreen extends ImGuiScreen implements TabImGui.Backdrop {
    private static final String MOD_VERSION = ModFileLocator.modVersion(TabAssembler.MOD_ID);

    private final Screen parent;
    private final ImBoolean animations;
    private final ImBoolean soberTabs;
    private final ImBoolean returnToGroupsOnOpen;
    private final ImBoolean askToSortNewMods;
    private boolean focusRequested = true;
    private @Nullable Runnable pendingAction;

    public SettingsScreen(Screen parent) {
        super(Component.translatable("tab_assembler.settings.title"));
        this.parent = parent;
        this.animations = new ImBoolean(TabGroupManager.get().animationsEnabled());
        this.soberTabs = new ImBoolean(TabGroupManager.get().soberTabsEnabled());
        this.returnToGroupsOnOpen = new ImBoolean(TabGroupManager.get().returnToGroupsOnOpen());
        this.askToSortNewMods = new ImBoolean(TabGroupManager.get().askToSortNewMods());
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
        float displayW = ImGui.getIO().getDisplaySizeX();
        float winW = Math.min(displayW - 16.0F * unit, 326.0F * unit);
        float innerW = winW - pad * 2.0F;

        ImGui.setNextWindowPos(displayW * 0.5F, ImGui.getIO().getDisplaySizeY() * 0.5F,
                ImGuiCond.Always, 0.5F, 0.5F);
        ImGui.setNextWindowSizeConstraints(winW, 0.0F, winW, Float.MAX_VALUE);
        if (pass.isInteractive() && focusRequested) {
            ImGui.setNextWindowFocus();
            focusRequested = false;
        }

        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, pad, pad);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 4.0F * unit, 6.0F * unit);

        int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoSavedSettings
                | ImGuiWindowFlags.AlwaysAutoResize;
        if (pass.isBackdrop()) {
            flags |= TabImGui.BACKDROP_FLAGS;
        }

        if (ImGuiPanel.LIGHT.begin("##tab_assembler_settings", flags)) {
            ImDrawList drawList = ImGui.getWindowDrawList();
            ImGuiWidgets.title(title);
            ImGuiWidgets.separator();

            if (ImGuiWidgets.toggle(Component.translatable("tab_assembler.settings.animations"),
                    animations) && pass.isInteractive()) {
                TabGroupManager.get().setAnimationsEnabled(animations.get());
            }

            if (ImGuiWidgets.toggle(Component.translatable("tab_assembler.settings.sober_tabs"),
                    soberTabs) && pass.isInteractive()) {
                TabGroupManager.get().setSoberTabsEnabled(soberTabs.get());
            }

            if (ImGuiWidgets.toggle(Component.translatable("tab_assembler.settings.return_to_groups_on_open"),
                    returnToGroupsOnOpen) && pass.isInteractive()) {
                TabGroupManager.get().setReturnToGroupsOnOpen(returnToGroupsOnOpen.get());
            }

            if (ImGuiWidgets.toggle(Component.translatable("tab_assembler.settings.ask_to_sort_new_mods"),
                    askToSortNewMods) && pass.isInteractive()) {
                TabGroupManager.get().setAskToSortNewMods(askToSortNewMods.get());
            }

            // Recognition Algorithm label + dropdown on the same line
            float rowX = ImGui.getCursorScreenPosX();
            float rowY = ImGui.getCursorScreenPosY();
            float dropdownH = 16.0F * unit;
            ImGuiText algoLabel = ImGuiText.of(Component.translatable("tab_assembler.settings.recognition_algorithm"))
                    .withColor(TabImGui.DARK_TEXT);
            algoLabel.draw(drawList, rowX, rowY + (dropdownH - algoLabel.height()) * 0.5F);

            float dropdownX = rowX + algoLabel.width() + 8.0F * unit;
            float dropdownW = Math.max(110.0F * unit, (rowX + innerW) - dropdownX);
            RecognitionAlgorithm currentAlgo = TabGroupManager.get().recognitionAlgorithm();
            ImGui.setCursorScreenPos(dropdownX, rowY);
            ImGui.setNextItemWidth(dropdownW);
            if (ImGuiWidgets.beginDropdown("recognition_algorithm", currentAlgo.displayName())) {
                for (RecognitionAlgorithm algo : RecognitionAlgorithm.values()) {
                    if (ImGuiWidgets.dropdownOption(algo.displayName()) && pass.isInteractive()) {
                        TabGroupManager.get().setRecognitionAlgorithm(algo);
                    }
                }
                ImGuiWidgets.endDropdown();
            }

            ImGui.setCursorScreenPos(rowX, rowY + dropdownH + 6.0F * unit);
            ImGuiWidgets.separator();

            // Footer: Mascot + Mod Name + Version on the left, Done button on the right
            float footerX = ImGui.getCursorScreenPosX();
            float footerY = ImGui.getCursorScreenPosY();
            float btnW = 64.0F * unit;
            float btnH = 18.0F * unit;
            float mascotSize = 16.0F * unit;

            ImGuiSprite.of(TabImGui.SPRITE_MASCOT)
                    .draw(drawList, footerX, footerY + (btnH - mascotSize) * 0.5F, mascotSize, mascotSize);

            ImGuiText modNameText = ImGuiText.of(Component.literal("Tab Assembler"))
                    .withColor(TabImGui.DARK_TEXT);
            ImGuiText versionText = ImGuiText.of(Component.literal("v" + MOD_VERSION))
                    .withColor(0x666666);
            float textX = footerX + mascotSize + 5.0F * unit;
            float textY = footerY + (btnH - modNameText.height()) * 0.5F;
            modNameText.draw(drawList, textX, textY);
            versionText.draw(drawList, textX + modNameText.width() + 4.0F * unit, textY);

            ImGui.setCursorScreenPos(footerX + Math.max(0.0F, innerW - btnW), footerY);
            if (ImGuiButton.of(Component.translatable("tab_assembler.settings.done"))
                    .withStyle(ImGuiButtonStyle.PRIMARY)
                    .withSize(btnW, btnH)
                    .withId("settings_done")
                    .submit() && pass.isInteractive()) {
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
