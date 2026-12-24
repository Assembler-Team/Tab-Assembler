package net.to0pa.tab_assembler.client.ui;

/**
 * Why a window is being drawn: as the screen the player is using, or as scenery behind the screen on top of it.
 */
enum RenderPass {
    INTERACTIVE,
    BACKDROP;

    boolean isInteractive() {
        return this == INTERACTIVE;
    }

    boolean isBackdrop() {
        return this == BACKDROP;
    }
}
