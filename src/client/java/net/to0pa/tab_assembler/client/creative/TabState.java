package net.to0pa.tab_assembler.client.creative;

/**
 * Whether a creative tab is drawn as the selected one. Tabs are drawn in one pass per state, because the
 * unselected ones go behind the inventory panel and the selected one in front of it.
 */
public enum TabState {
    UNSELECTED,
    SELECTED;

    public static TabState of(boolean selected) {
        return selected ? SELECTED : UNSELECTED;
    }

    public boolean isSelected() {
        return this == SELECTED;
    }
}
