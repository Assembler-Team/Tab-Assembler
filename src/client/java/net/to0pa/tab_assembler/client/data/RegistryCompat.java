package net.to0pa.tab_assembler.client.data;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

public final class RegistryCompat {
    private RegistryCompat() {
    }

    public static @Nullable ResourceLocation getTabId(CreativeModeTab tab) {
        return BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab);
    }

    public static @Nullable CreativeModeTab getTab(ResourceLocation id) {
        //? if >=1.21.2 {
        /*return BuiltInRegistries.CREATIVE_MODE_TAB.getValue(id);
        *///?} else {
        return BuiltInRegistries.CREATIVE_MODE_TAB.get(id);
        //?}
    }

    public static ResourceLocation getItemId(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    public static ItemStack resolveItemStack(ResourceLocation itemId) {
        //? if >=1.21.2 {
        /*Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(itemId);
        Item item = opt.orElse(Items.CHEST);
        *///?} else {
        Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(itemId);
        Item item = opt.orElse(Items.CHEST);
        //?}
        if (item == Items.AIR) {
            return new ItemStack(Items.CHEST);
        }
        return new ItemStack(item);
    }

    public static @Nullable ResourceLocation parseId(String raw) {
        return ResourceLocation.tryParse(raw);
    }
}
