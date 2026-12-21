package net.to0pa.tab_assembler.client.data;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class TabGroupManager {
    public static final String VANILLA_GROUP_ID = "vanilla";
    public static final String MISC_GROUP_ID = "misc";

    private static final TabGroupManager INSTANCE = new TabGroupManager();

    private final List<TabGroup> groups = new ArrayList<>();
    private boolean initialized;
    private boolean userEdited;
    private boolean initialModrinthLookupStarted;
    private boolean disableAnimations;

    private @Nullable String openGroupId;
    private final Map<String, ResourceLocation> lastTabPerGroup = new HashMap<>();
    private int groupPage;
    private int tabPage;

    private TabGroupManager() {
    }

    public static TabGroupManager get() {
        return INSTANCE;
    }

    public static boolean isSpecialTab(CreativeModeTab tab) {
        CreativeModeTab.Type type = tab.getType();
        return type == CreativeModeTab.Type.HOTBAR
                || type == CreativeModeTab.Type.SEARCH
                || type == CreativeModeTab.Type.INVENTORY;
    }

    public void ensureLoaded() {
        if (!initialized) {
            initialized = true;
            TabGroupConfig loaded = TabGroupConfig.load();
            groups.clear();
            if (loaded != null) {
                this.disableAnimations = loaded.disableAnimations();
            }
            if (loaded != null && !loaded.groups().isEmpty()) {
                for (TabGroup g : loaded.groups()) {
                    groups.add(g.copy());
                }
            } else {
                groups.addAll(createDefaultGroups(Map.of()));
                save();
                startInitialModrinthSetup();
            }
        }
        reconcileWithActiveTabs();
    }

    private void startInitialModrinthSetup() {
        if (initialModrinthLookupStarted) {
            return;
        }
        Set<String> modIds = collectNonVanillaModIds();
        if (modIds.isEmpty()) {
            return;
        }
        initialModrinthLookupStarted = true;
        ModrinthTagResolver.resolveAsync(modIds).thenAccept(resolved -> {
            if (resolved.isEmpty()) {
                return;
            }
            Minecraft.getInstance().execute(() -> {
                if (userEdited) {
                    return;
                }
                groups.clear();
                groups.addAll(createDefaultGroups(resolved));
                if (openGroupId != null && findGroup(openGroupId) == null) {
                    openGroupId = null;
                }
                groupPage = 0;
                tabPage = 0;
                save();
            });
        });
    }

    public void resolveDefaultGroupsAsync(Consumer<List<TabGroup>> onReady) {
        Set<String> modIds = collectNonVanillaModIds();
        if (modIds.isEmpty()) {
            onReady.accept(createDefaultGroups(Map.of()));
            return;
        }
        ModrinthTagResolver.resolveAsync(modIds).thenAccept(resolved ->
                Minecraft.getInstance().execute(() -> onReady.accept(createDefaultGroups(resolved))));
    }

    private Set<String> collectNonVanillaModIds() {
        Set<String> modIds = new HashSet<>();
        for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
            if (isSpecialTab(tab)) {
                continue;
            }
            ResourceLocation id = RegistryCompat.getTabId(tab);
            if (id != null && !"minecraft".equals(id.getNamespace())) {
                modIds.add(id.getNamespace());
            }
        }
        return modIds;
    }

    public List<TabGroup> createDefaultGroups() {
        Map<String, ModrinthCategory> cached = new HashMap<>();
        for (String modId : collectNonVanillaModIds()) {
            ModrinthCategory cat = ModrinthTagResolver.cached(modId);
            if (cat != null) {
                cached.put(modId, cat);
            }
        }
        return createDefaultGroups(cached);
    }

    public List<TabGroup> createDefaultGroups(Map<String, ModrinthCategory> modCategories) {
        List<ResourceLocation> vanillaTabs = new ArrayList<>();
        Map<ModrinthCategory, List<ResourceLocation>> taggedTabs = new EnumMap<>(ModrinthCategory.class);
        List<ResourceLocation> miscTabs = new ArrayList<>();

        for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
            if (isSpecialTab(tab)) {
                continue;
            }
            ResourceLocation id = RegistryCompat.getTabId(tab);
            if (id == null) {
                continue;
            }
            if ("minecraft".equals(id.getNamespace())) {
                vanillaTabs.add(id);
            } else {
                ModrinthCategory category = modCategories.get(id.getNamespace());
                if (category != null) {
                    taggedTabs.computeIfAbsent(category, k -> new ArrayList<>()).add(id);
                } else {
                    miscTabs.add(id);
                }
            }
        }

        String vanillaName = I18n.exists("tab_assembler.group.vanilla")
                ? I18n.get("tab_assembler.group.vanilla")
                : "Vanilla";
        String miscName = I18n.exists("tab_assembler.group.misc")
                ? I18n.get("tab_assembler.group.misc")
                : "Misc";

        List<TabGroup> defaults = new ArrayList<>();
        defaults.add(new TabGroup(VANILLA_GROUP_ID, vanillaName, TabGroup.DEFAULT_VANILLA_ICON,
                TabGroup.DEFAULT_VANILLA_COLOR, vanillaTabs));

        // Only create Modrinth category groups if at least one installed mod has that tag
        for (ModrinthCategory category : ModrinthCategory.values()) {
            List<ResourceLocation> tabs = taggedTabs.get(category);
            if (tabs != null && !tabs.isEmpty()) {
                defaults.add(category.createGroup(tabs));
            }
        }

        defaults.add(new TabGroup(MISC_GROUP_ID, miscName, TabGroup.DEFAULT_MISC_ICON,
                TabGroup.DEFAULT_MISC_COLOR, miscTabs));
        return defaults;
    }

    public void reconcileWithActiveTabs() {
        if (groups.isEmpty()) {
            groups.addAll(createDefaultGroups());
        }

        Set<ResourceLocation> assigned = new HashSet<>();
        boolean changed = false;

        for (TabGroup group : groups) {
            List<ResourceLocation> unique = new ArrayList<>();
            for (ResourceLocation tabId : group.tabs()) {
                if (assigned.add(tabId)) {
                    unique.add(tabId);
                } else {
                    changed = true;
                }
            }
            if (unique.size() != group.tabs().size()) {
                group.tabs().clear();
                group.tabs().addAll(unique);
            }
        }

        TabGroup vanillaGroup = findGroup(VANILLA_GROUP_ID);
        TabGroup miscGroup = findGroup(MISC_GROUP_ID);
        TabGroup fallbackGroup = miscGroup != null ? miscGroup : groups.get(groups.size() - 1);

        // Any newly installed mod tab goes to Misc by default
        for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
            if (isSpecialTab(tab)) {
                continue;
            }
            ResourceLocation id = RegistryCompat.getTabId(tab);
            if (id == null || assigned.contains(id)) {
                continue;
            }
            if ("minecraft".equals(id.getNamespace()) && vanillaGroup != null) {
                vanillaGroup.tabs().add(id);
            } else {
                fallbackGroup.tabs().add(id);
            }
            assigned.add(id);
            changed = true;
        }

        if (changed) {
            save();
        }
    }

    public List<TabGroup> groups() {
        ensureLoaded();
        return groups;
    }

    public List<TabGroup> copyGroupsForEditing() {
        ensureLoaded();
        List<TabGroup> copy = new ArrayList<>(groups.size());
        for (TabGroup group : groups) {
            copy.add(group.copy());
        }
        return copy;
    }

    public void applyEditedGroups(List<TabGroup> edited) {
        userEdited = true;
        groups.clear();
        for (TabGroup group : edited) {
            groups.add(group.copy());
        }
        if (groups.isEmpty()) {
            groups.addAll(createDefaultGroups());
        }
        initialized = true;
        reconcileWithActiveTabs();
        if (openGroupId != null && findGroup(openGroupId) == null) {
            openGroupId = null;
        }
        groupPage = 0;
        tabPage = 0;
        save();
    }

    public void save() {
        TabGroupConfig.save(new TabGroupConfig(List.copyOf(groups), disableAnimations));
    }

    public boolean isDisableAnimations() {
        ensureLoaded();
        return disableAnimations;
    }

    public boolean animationsEnabled() {
        return !isDisableAnimations();
    }

    public void setDisableAnimations(boolean disableAnimations) {
        ensureLoaded();
        if (this.disableAnimations != disableAnimations) {
            this.disableAnimations = disableAnimations;
            save();
        }
    }

    public @Nullable TabGroup findGroup(String id) {
        for (TabGroup group : groups) {
            if (group.id().equals(id)) {
                return group;
            }
        }
        return null;
    }

    public @Nullable TabGroup findGroupContaining(CreativeModeTab tab) {
        ResourceLocation id = RegistryCompat.getTabId(tab);
        if (id == null) {
            return null;
        }
        for (TabGroup group : groups()) {
            if (group.tabs().contains(id)) {
                return group;
            }
        }
        return null;
    }

    public List<CreativeModeTab> visibleTabsInGroup(TabGroup group) {
        List<CreativeModeTab> activeTabs = CreativeModeTabs.tabs();
        Set<CreativeModeTab> activeSet = new HashSet<>(activeTabs);
        List<CreativeModeTab> result = new ArrayList<>();
        for (ResourceLocation tabId : group.tabs()) {
            CreativeModeTab tab = RegistryCompat.getTab(tabId);
            if (tab != null && !isSpecialTab(tab) && activeSet.contains(tab)) {
                result.add(tab);
            }
        }
        return result;
    }

    public List<CreativeModeTab> specialTabs() {
        List<CreativeModeTab> result = new ArrayList<>();
        for (CreativeModeTab tab : CreativeModeTabs.tabs()) {
            if (isSpecialTab(tab)) {
                result.add(tab);
            }
        }
        return result;
    }

    public @Nullable TabGroup openGroup() {
        if (openGroupId == null) {
            return null;
        }
        TabGroup group = findGroup(openGroupId);
        if (group == null) {
            openGroupId = null;
        }
        return group;
    }

    public void openGroup(@Nullable TabGroup group) {
        this.openGroupId = group == null ? null : group.id();
        this.tabPage = 0;
    }

    public void closeGroup() {
        this.openGroupId = null;
        this.tabPage = 0;
    }

    public void rememberSelectedTab(CreativeModeTab tab) {
        if (isSpecialTab(tab)) {
            return;
        }
        ResourceLocation tabId = RegistryCompat.getTabId(tab);
        if (tabId == null) {
            return;
        }
        TabGroup owner = findGroupContaining(tab);
        if (owner != null) {
            lastTabPerGroup.put(owner.id(), tabId);
        }
    }

    public @Nullable CreativeModeTab preferredTabForGroup(TabGroup group) {
        List<CreativeModeTab> visible = visibleTabsInGroup(group);
        if (visible.isEmpty()) {
            return null;
        }
        ResourceLocation lastId = lastTabPerGroup.get(group.id());
        if (lastId != null) {
            CreativeModeTab lastTab = RegistryCompat.getTab(lastId);
            if (lastTab != null && visible.contains(lastTab)) {
                return lastTab;
            }
        }
        return visible.get(0);
    }

    public int groupPage() {
        return groupPage;
    }

    public void setGroupPage(int page) {
        this.groupPage = Math.max(0, page);
    }

    public int tabPage() {
        return tabPage;
    }

    public void setTabPage(int page) {
        this.tabPage = Math.max(0, page);
    }

    public String nextUniqueGroupId(List<TabGroup> currentGroups) {
        Set<String> used = new HashSet<>();
        for (TabGroup g : currentGroups) {
            used.add(g.id());
        }
        int n = 1;
        while (used.contains("group_" + n)) {
            n++;
        }
        return "group_" + n;
    }
}
