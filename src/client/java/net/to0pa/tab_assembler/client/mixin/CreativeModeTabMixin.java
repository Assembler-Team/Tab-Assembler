package net.to0pa.tab_assembler.client.mixin;

import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.world.item.CreativeModeTab;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import org.jetbrains.annotations.ApiStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@ApiStatus.Internal
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(CreativeModeTab.class)
public abstract class CreativeModeTabMixin {
    @Inject(method = "shouldDisplay", at = @At("HEAD"), cancellable = true)
    private void tab_assembler$alwaysDisplayCustomTabs(CallbackInfoReturnable<Boolean> cir) {
        if (TabGroupManager.get().findCustomTabId((CreativeModeTab) (Object) this) != null) {
            cir.setReturnValue(true);
        }
    }
}
