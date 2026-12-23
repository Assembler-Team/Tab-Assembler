package net.to0pa.tab_assembler.client.data;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SpawnEggItem;
import org.jspecify.annotations.Nullable;

//? if >=1.20.5 {
import net.minecraft.core.component.DataComponents;
//?} else {
/*import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.TieredItem;
*///?}

import java.util.Optional;

public final class RegistryCompat {
    private RegistryCompat() {
    }

    public static @Nullable ResourceLocation getTabId(CreativeModeTab tab) {
        ResourceLocation builtIn = BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab);
        if (builtIn != null) {
            return builtIn;
        }
        return TabGroupManager.get().findCustomTabId(tab);
    }

    public static @Nullable CreativeModeTab getTab(ResourceLocation id) {
        //? if >=1.21.2 {
        /*CreativeModeTab builtIn = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(id);
        *///?} else {
        CreativeModeTab builtIn = BuiltInRegistries.CREATIVE_MODE_TAB.get(id);
        //?}
        if (builtIn != null) {
            return builtIn;
        }
        return TabGroupManager.get().findCustomTab(id);
    }

    public static ResourceLocation getItemId(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    public static boolean itemExists(ResourceLocation itemId) {
        Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(itemId);
        return opt.isPresent() && opt.get() != Items.AIR;
    }

    public static ItemStack resolveItemStack(ResourceLocation itemId) {
        Optional<Item> opt = BuiltInRegistries.ITEM.getOptional(itemId);
        Item item = opt.orElse(Items.CHEST);
        if (item == Items.AIR) {
            return new ItemStack(Items.CHEST);
        }
        return new ItemStack(item);
    }

    public static boolean isEdible(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        //? if >=1.20.5 {
        return stack.has(DataComponents.FOOD);
        //?} else {
        /*return stack.isEdible();
        *///?}
    }

    public static boolean isSpawnEgg(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof SpawnEggItem;
    }

    public static boolean isBlockItem(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem;
    }

    public static boolean isEquipment(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (item instanceof BowItem || item instanceof CrossbowItem || item instanceof ShieldItem) {
            return true;
        }
        //? if >=1.21.2 {
        /*return stack.has(DataComponents.EQUIPPABLE)
                || stack.has(DataComponents.TOOL)
                || stack.has(DataComponents.WEAPON)
                || stack.isDamageableItem();
        *///?} elif >=1.20.5 {
        return stack.has(DataComponents.TOOL) || stack.isDamageableItem();
        //?} else {
        /*return item instanceof ArmorItem || item instanceof TieredItem || stack.isDamageableItem();
        *///?}
    }

    public static @Nullable ResourceLocation parseId(String raw) {
        return ResourceLocation.tryParse(raw);
    }
}
