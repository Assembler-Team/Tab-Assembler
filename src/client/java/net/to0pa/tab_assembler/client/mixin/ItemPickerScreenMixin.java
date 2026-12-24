package net.to0pa.tab_assembler.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.macuguita.assembler_core.client.api.anim.SmoothScroll;
import com.macuguita.assembler_core.client.api.picker.ItemPickerScreen;
import com.macuguita.assembler_core.client.api.render.ImGuiSprite;
import com.macuguita.imgui.ImDrawList;
import com.macuguita.imgui.type.ImString;
import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.world.item.ItemStack;
import net.to0pa.tab_assembler.client.ui.PickerTabGroups;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Predicate;

@ApiStatus.Internal
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(ItemPickerScreen.class)
abstract class ItemPickerScreenMixin {
    @Shadow(remap = false)
    private static int lastItemTab;

    @Shadow(remap = false)
    private static int lastBlockTab;

    @Shadow(remap = false)
    @Final
    private boolean blocks;

    @Shadow(remap = false)
    @Final
    private Predicate<ItemStack> filter;

    @Shadow(remap = false)
    @Final
    private List<?> tabs;

    @Shadow(remap = false)
    @Final
    private ImString search;

    @Shadow(remap = false)
    @Final
    private SmoothScroll scroll;

    @Shadow(remap = false)
    private int tab;

    @Shadow(remap = false)
    protected abstract void refresh();

    @Unique
    private @Nullable PickerTabGroups tab_assembler$groups;

    @Unique
    private boolean tab_assembler$needsRestore;

    @Unique
    private @Nullable Runnable tab_assembler$pendingFolderAction;

    @Inject(method = "buildTabs", at = @At("TAIL"), remap = false)
    private void tab_assembler$onBuildTabs(CallbackInfo ci) {
        if (this.tabs.isEmpty()) {
            this.tab_assembler$groups = null;
            this.tab_assembler$needsRestore = false;
            return;
        }
        this.tab_assembler$groups = PickerTabGroups.build(
                this.blocks ? PickerTabGroups.Kind.BLOCKS : PickerTabGroups.Kind.ITEMS,
                this.filter, this.tabs.size()).orElse(null);
        this.tab_assembler$needsRestore = this.tab_assembler$groups != null;
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void tab_assembler$onInit(CallbackInfo ci) {
        if (this.tab_assembler$needsRestore && this.tab_assembler$groups != null) {
            this.tab_assembler$needsRestore = false;
            this.tab_assembler$groups.restoreOpenFolder(this.tab);
        }
    }

    @WrapOperation(
            method = "renderPanel",
            at = @At(value = "INVOKE", target = "Ljava/util/List;size()I"),
            remap = false
    )
    private int tab_assembler$wrapTabBarSize(List<?> instance, Operation<Integer> original) {
        if (instance == this.tabs && this.tab_assembler$groups != null) {
            return this.tab_assembler$groups.visibleBarCount();
        }
        return original.call(instance);
    }

    @WrapOperation(
            method = "renderPanel",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/macuguita/assembler_core/client/api/picker/ItemPickerScreen;tabButton(Lcom/macuguita/imgui/ImDrawList;Lcom/macuguita/assembler_core/client/api/render/ImGuiSprite;IFF)V"
            ),
            remap = false
    )
    private void tab_assembler$wrapTabButton(ItemPickerScreen instance, ImDrawList drawList, ImGuiSprite slotSprite,
                                             int index, float slot, float unit, Operation<Void> original) {
        PickerTabGroups groups = this.tab_assembler$groups;
        if (groups == null) {
            original.call(instance, drawList, slotSprite, index, slot, unit);
            return;
        }
        groups.renderBarSlot(
                drawList,
                slotSprite,
                index,
                slot,
                unit,
                this.tab,
                nativeIndex -> {
                    int previousTab = this.tab;
                    original.call(instance, drawList, slotSprite, nativeIndex, slot, unit);
                    if (this.tab != previousTab) {
                        groups.rememberTab(this.tab);
                    }
                },
                this::tab_assembler$selectNativeTab,
                action -> this.tab_assembler$pendingFolderAction = action
        );
    }

    @Inject(method = "renderPanel", at = @At("TAIL"), remap = false)
    private void tab_assembler$afterRenderPanel(float unit, CallbackInfo ci) {
        if (this.tab_assembler$pendingFolderAction != null) {
            Runnable action = this.tab_assembler$pendingFolderAction;
            this.tab_assembler$pendingFolderAction = null;
            action.run();
        }
    }

    @Unique
    private void tab_assembler$selectNativeTab(int index) {
        if (index < 0 || index >= this.tabs.size()) {
            return;
        }
        this.tab = index;
        if (this.blocks) {
            lastBlockTab = index;
        } else {
            lastItemTab = index;
        }
        this.search.set("");
        this.refresh();
        this.scroll.reset();
        if (this.tab_assembler$groups != null) {
            this.tab_assembler$groups.rememberTab(index);
        }
    }
}
