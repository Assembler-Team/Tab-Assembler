package net.to0pa.tab_assembler.client.creative;

import org.jetbrains.annotations.ApiStatus;

/**
 * Tracks whether the currently selected creative tab is managed by Create: Simulated / Aeronautics
 * so Tab Assembler can keep smooth scrolling active and synchronize banner rendering with it.
 */
@ApiStatus.Internal
public final class SimulatedCompat {
    private static boolean activeForSelectedTab;

    private SimulatedCompat() {
    }

    public static void onBeforeSelectTab() {
        activeForSelectedTab = false;
    }

    public static void onSimulatedTabPadded() {
        activeForSelectedTab = true;
    }

    public static boolean isActiveForSelectedTab() {
        return activeForSelectedTab;
    }
}
