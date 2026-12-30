//? if <26.1 {
package net.to0pa.tab_assembler.client.mixin;

import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.world.item.CreativeModeTab;
import net.to0pa.tab_assembler.client.creative.SimulatedCompat;
import org.jetbrains.annotations.ApiStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

// Marks tabs managed by MilkyWayLib's TabSectionRegistry so smooth scroll stays active on them.
@ApiStatus.Internal
@Pseudo
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(targets = "net.galaxihd.milkywaylib.client.creativetab.TabSectionRegistry", remap = false)
abstract class MilkyWayTabRegistryMixin {
    @Inject(method = "getSections", at = @At("RETURN"), require = 0)
    private static void tab_assembler$onGetSections(CreativeModeTab tab, CallbackInfoReturnable<List<?>> cir) {
        List<?> sections = cir.getReturnValue();
        if (sections != null && !sections.isEmpty()) {
            SimulatedCompat.onSimulatedTabPadded();
        }
    }
}
//?}
