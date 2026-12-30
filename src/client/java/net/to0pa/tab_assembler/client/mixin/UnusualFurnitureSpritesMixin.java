package net.to0pa.tab_assembler.client.mixin;

//? if >=1.20.2 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.kikugie.fletching_table.mixin.MixinEnvironment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.to0pa.tab_assembler.client.creative.CreativeScrollView;
import org.jetbrains.annotations.ApiStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// Shifts and scissors Unusual Furniture's creative group slot backgrounds and badges during smooth scroll.
@ApiStatus.Internal
@Pseudo
@MixinEnvironment(type = MixinEnvironment.Env.CLIENT)
@Mixin(targets = "net.to0pa.unusual_furniture.client.UFGuiSprites", remap = false)
abstract class UnusualFurnitureSpritesMixin {
    @WrapMethod(method = "blit", require = 0)
    private static void tab_assembler$scrollGroupSprites(GuiGraphics graphics, ResourceLocation sprite,
                                                         int x, int y, int width, int height,
                                                         Operation<Void> original) {
        if (sprite.getPath().startsWith("creative_group/")
                && Minecraft.getInstance().screen instanceof CreativeScrollView view) {
            int fracPx = view.tab_assembler$scrollPixelOffset();
            if (fracPx > 0) {
                int leftPos = view.tab_assembler$leftPos();
                int topPos = view.tab_assembler$topPos();
                graphics.enableScissor(leftPos + 8, topPos + 18, leftPos + 170, topPos + 106);
                original.call(graphics, sprite, x, y - fracPx, width, height);
                graphics.disableScissor();
                return;
            }
        }
        original.call(graphics, sprite, x, y, width, height);
    }
}
//?}
