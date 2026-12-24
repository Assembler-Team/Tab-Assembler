package net.to0pa.tab_assembler.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.world.item.CreativeModeTab;
import net.to0pa.tab_assembler.client.data.TabGroupManager;
import org.jetbrains.annotations.ApiStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@ApiStatus.Internal
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(CreativeModeTab.class)
abstract class CreativeModeTabMixin {
    @ModifyReturnValue(method = "shouldDisplay", at = @At("RETURN"))
    private boolean tab_assembler$alwaysDisplayCustomTabs(boolean original) {
        return original || TabGroupManager.get().findCustomTabId((CreativeModeTab) (Object) this).isPresent();
    }
}
