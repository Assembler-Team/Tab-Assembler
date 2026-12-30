package net.to0pa.tab_assembler.client.creative;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public interface CreativeScrollView {
    boolean tab_assembler$isScrollingCreativeSlot(Slot slot);

    boolean tab_assembler$isCategoryRowSlot(Slot slot);

    int tab_assembler$scrollPixelOffset();

    int tab_assembler$scrollBaseRow();

    int tab_assembler$leftPos();

    int tab_assembler$topPos();

    void tab_assembler$renderPeekingScrollRow(GuiGraphics graphics);
}
