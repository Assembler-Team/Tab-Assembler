package net.to0pa.tab_assembler.client.mixin;

//? if >=1.20.2 {
import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.world.item.ItemStack;
import net.to0pa.tab_assembler.client.creative.UnusualFurnitureCompat;
import org.jetbrains.annotations.ApiStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Optional;

// Registers a zero-reflection bridge to Unusual Furniture's creative group state for peeking scroll rows.
@ApiStatus.Internal
@Pseudo
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(targets = "net.to0pa.unusual_furniture.client.UFCreativeTabGrouping", remap = false)
abstract class UnusualFurnitureGroupingMixin {
    @Unique
    private static boolean tab_assembler$registered;

    @Shadow
    public static Optional<String> groupKeyFor(ItemStack stack) {
        throw new AssertionError();
    }

    @Shadow
    public static boolean isGroupMember(ItemStack stack) {
        throw new AssertionError();
    }

    @Shadow
    public static boolean isExpanded(String key) {
        throw new AssertionError();
    }

    @Inject(method = "buildDisplayItems", at = @At("HEAD"), require = 0)
    private static void tab_assembler$registerBridge(CallbackInfoReturnable<List<ItemStack>> cir) {
        if (tab_assembler$registered) {
            return;
        }
        tab_assembler$registered = true;
        UnusualFurnitureCompat.register(new UnusualFurnitureCompat.Provider() {
            @Override
            public Optional<String> groupKeyFor(ItemStack stack) {
                return UnusualFurnitureGroupingMixin.groupKeyFor(stack);
            }

            @Override
            public boolean isGroupMember(ItemStack stack) {
                return UnusualFurnitureGroupingMixin.isGroupMember(stack);
            }

            @Override
            public boolean isExpanded(String key) {
                return UnusualFurnitureGroupingMixin.isExpanded(key);
            }
        });
    }
}
//?}
