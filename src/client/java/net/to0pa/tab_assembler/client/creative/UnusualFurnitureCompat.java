package net.to0pa.tab_assembler.client.creative;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Optional smooth-scroll bridge for Unusual Furniture's collapsible creative tab groups.
 */
@ApiStatus.Internal
public final class UnusualFurnitureCompat {
    public interface Provider {
        Optional<String> groupKeyFor(ItemStack stack);

        boolean isGroupMember(ItemStack stack);

        boolean isExpanded(String key);
    }

    private static final ResourceLocation OPEN_SLOT_SPRITE =
            ResourceLocation.fromNamespaceAndPath("unusual_furniture", "creative_group/open");
    private static final ResourceLocation CLOSED_SLOT_SPRITE =
            ResourceLocation.fromNamespaceAndPath("unusual_furniture", "creative_group/closed");
    private static final ResourceLocation EXPAND_SPRITE =
            ResourceLocation.fromNamespaceAndPath("unusual_furniture", "creative_group/expand");
    private static final ResourceLocation COLLAPSE_SPRITE =
            ResourceLocation.fromNamespaceAndPath("unusual_furniture", "creative_group/collapse");

    private static @Nullable Provider provider;

    private UnusualFurnitureCompat() {
    }

    public static void register(Provider newProvider) {
        provider = newProvider;
    }

    public static boolean isActive() {
        return provider != null;
    }

    public static @Nullable ResourceLocation slotSpriteFor(ItemStack stack) {
        Provider p = provider;
        if (p == null || stack.isEmpty()) {
            return null;
        }
        Optional<String> key = p.groupKeyFor(stack);
        if (key.isPresent()) {
            return p.isExpanded(key.get()) ? OPEN_SLOT_SPRITE : CLOSED_SLOT_SPRITE;
        }
        return p.isGroupMember(stack) ? CLOSED_SLOT_SPRITE : null;
    }

    public static @Nullable ResourceLocation badgeSpriteFor(ItemStack stack) {
        Provider p = provider;
        if (p == null || stack.isEmpty()) {
            return null;
        }
        Optional<String> key = p.groupKeyFor(stack);
        if (key.isEmpty()) {
            return null;
        }
        return p.isExpanded(key.get()) ? COLLAPSE_SPRITE : EXPAND_SPRITE;
    }
}
