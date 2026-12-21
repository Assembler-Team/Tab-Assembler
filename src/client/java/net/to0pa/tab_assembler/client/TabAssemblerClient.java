package net.to0pa.tab_assembler.client;

import net.to0pa.tab_assembler.TabAssembler;

public final class TabAssemblerClient {
    private TabAssemblerClient() {
    }

    public static void init() {
        TabAssembler.LOGGER.info("Initializing Tab Assembler client");
    }
}
