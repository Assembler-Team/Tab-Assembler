package net.to0pa.tab_assembler;

import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TabAssembler {
    public static final String MOD_ID = "tab_assembler";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private TabAssembler() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
