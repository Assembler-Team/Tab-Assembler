package net.to0pa.tab_assembler.client.data;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.to0pa.tab_assembler.TabAssembler;
import net.to0pa.tab_assembler.client.mixin.CreativeModeTabAccessor;
import org.jspecify.annotations.Nullable;

//? if fabric && >=26.1 {
/*import net.fabricmc.fabric.impl.creativetab.FabricCreativeModeTabImpl;
*///?} elif fabric && >=1.21 {
import net.fabricmc.fabric.impl.itemgroup.FabricItemGroupImpl;
//?} elif fabric {
/*import net.fabricmc.fabric.impl.itemgroup.FabricItemGroup;
*///?}

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

public final class TabGroupManager {
    public static final String VANILLA_GROUP_ID = "vanilla";
    public static final String MISC_GROUP_ID = "misc";

    private static final TabGroupManager INSTANCE = new TabGroupManager();

    private final List<TabGroup> groups = new ArrayList<>();
    private final List<ResourceLocation> hiddenTabs = new ArrayList<>();
    private final List<CustomTab> customTabs = new ArrayList<>();
    private final Map<ResourceLocation, CreativeModeTab> runtimeCustomTabs = new LinkedHashMap<>();
    private final Map<CreativeModeTab, ResourceLocation> runtimeCustomTabIds = new IdentityHashMap<>();
    private final Map<CreativeModeTab, CustomTab> runtimeCustomTabDefs = new IdentityHashMap<>();
    private final Map<CreativeModeTab, Map<Integer, CustomTab.CategoryHeader>> runtimeCustomTabCategories = new IdentityHashMap<>();
    private final Map<ResourceLocation, Set<Integer>> collapsedCustomCategories = new HashMap<>();
    private boolean initialized;
    private boolean userEdited;
    private boolean initialModrinthLookupStarted;
    private boolean animations = true;
    private boolean soberTabs;
    private boolean returnToGroupsOnOpen;
    private boolean askToSortNewMods = true;
    private RecognitionAlgorithm recognitionAlgorithm = RecognitionAlgorithm.NAIVE_BAYES;

    private final List<ResourceLocation> pendingNewModTabs = new ArrayList<>();
    private final Map<String, Integer> pendingNewModCallouts = new LinkedHashMap<>();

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
            Optional<TabGroupConfig> loaded = TabGroupConfig.load();
            groups.clear();
            hiddenTabs.clear();
            customTabs.clear();
            loaded.ifPresent(config -> {
                this.animations = config.animations();
                this.soberTabs = config.soberTabs();
                this.returnToGroupsOnOpen = config.returnToGroupsOnOpen();
                this.askToSortNewMods = config.askToSortNewMods();
                this.recognitionAlgorithm = config.recognitionAlgorithm();
                this.hiddenTabs.addAll(config.hiddenTabs());
                for (CustomTab customTab : config.customTabs()) {
                    this.customTabs.add(customTab.copy());
                }
            });
            rebuildRuntimeCustomTabs();
            if (loaded.isPresent() && !loaded.get().groups().isEmpty()) {
                for (TabGroup group : loaded.get().groups()) {
                    groups.add(group.copy());
                }
            } else {
                groups.addAll(createDefaultGroups(Map.of()));
                save();
                if (this.recognitionAlgorithm == RecognitionAlgorithm.MODRINTH) {
                    startInitialModrinthSetup();
                }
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
                closeMissingOpenGroup();
                groupPage = 0;
                tabPage = 0;
                save();
            });
        });
    }

    public void resolveDefaultGroupsAsync(Consumer<List<TabGroup>> onReady) {
        if (recognitionAlgorithm == RecognitionAlgorithm.NAIVE_BAYES) {
            onReady.accept(createDefaultGroups(Map.of()));
            return;
        }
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
            RegistryCompat.getTabId(tab)
                    .map(ResourceLocation::getNamespace)
                    .filter(namespace -> !"minecraft".equals(namespace))
                    .ifPresent(modIds::add);
        }
        return modIds;
    }

    public List<TabGroup> createDefaultGroups() {
        Map<String, ModrinthTagResolver.ModrinthProjectTags> cached = new HashMap<>();
        for (String modId : collectNonVanillaModIds()) {
            ModrinthTagResolver.cached(modId).ifPresent(tags -> cached.put(modId, tags));
        }
        return createDefaultGroups(cached);
    }

    public List<TabGroup> createDefaultGroups(Map<String, ModrinthTagResolver.ModrinthProjectTags> modrinthTags) {
        List<ResourceLocation> vanillaTabs = new ArrayList<>();
        List<CreativeModeTab> modTabs = new ArrayList<>();
        Map<CreativeModeTab, ResourceLocation> modTabIds = new HashMap<>();
        Map<String, ModFileLocator.ModMeta> metaCache = new HashMap<>();

        for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
            if (isSpecialTab(tab)) {
                continue;
            }
            Optional<ResourceLocation> tabId = RegistryCompat.getTabId(tab);
            if (tabId.isEmpty()) {
                continue;
            }
            ResourceLocation id = tabId.get();
            if ("minecraft".equals(id.getNamespace())) {
                vanillaTabs.add(id);
            } else {
                modTabs.add(tab);
                modTabIds.put(tab, id);
                metaCache.computeIfAbsent(id.getNamespace(), ModFileLocator::readModMeta);
            }
        }

        // Pass 1: Group popular mod ecosystems (Create + addons, Farmer's Delight + addons, AE2, etc.)
        Map<ModEcosystem, List<ResourceLocation>> ecosystemCandidates = new EnumMap<>(ModEcosystem.class);
        Map<ResourceLocation, ModEcosystem> tabToEcosystem = new HashMap<>();
        for (CreativeModeTab tab : modTabs) {
            ResourceLocation id = modTabIds.get(tab);
            ModFileLocator.ModMeta meta = metaCache.getOrDefault(id.getNamespace(), ModFileLocator.ModMeta.empty(id.getNamespace()));
            ModEcosystem.detect(id.getNamespace(), meta, tab.getDisplayName().getString()).ifPresent(ecosystem -> {
                ecosystemCandidates.computeIfAbsent(ecosystem, key -> new ArrayList<>()).add(id);
                tabToEcosystem.put(id, ecosystem);
            });
        }

        Set<ModEcosystem> activeEcosystems = new HashSet<>();
        for (Map.Entry<ModEcosystem, List<ResourceLocation>> entry : ecosystemCandidates.entrySet()) {
            if (entry.getValue().size() >= entry.getKey().minTabsToCreate()) {
                activeEcosystems.add(entry.getKey());
            }
        }

        // Pass 2: Classify all remaining mod tabs according to the chosen recognition algorithm
        Map<ModrinthCategory, List<ResourceLocation>> classifiedTabs = new EnumMap<>(ModrinthCategory.class);
        List<ResourceLocation> miscTabs = new ArrayList<>();
        if (recognitionAlgorithm == RecognitionAlgorithm.MODRINTH) {
            for (CreativeModeTab tab : modTabs) {
                ResourceLocation id = modTabIds.get(tab);
                ModEcosystem ecosystem = tabToEcosystem.get(id);
                if (ecosystem != null && activeEcosystems.contains(ecosystem)) {
                    continue;
                }
                Optional<ModrinthCategory> category = ModrinthCategory.pickBest(
                        modrinthTags.getOrDefault(id.getNamespace(), ModrinthTagResolver.ModrinthProjectTags.EMPTY));
                category.map(found -> classifiedTabs.computeIfAbsent(found, key -> new ArrayList<>()))
                        .orElse(miscTabs)
                        .add(id);
            }
        } else {
            // Group remaining tabs by modId so multi-tab mods stay coherent in a single consensus category
            Map<String, List<CreativeModeTab>> tabsByMod = new LinkedHashMap<>();
            for (CreativeModeTab tab : modTabs) {
                ResourceLocation id = modTabIds.get(tab);
                ModEcosystem ecosystem = tabToEcosystem.get(id);
                if (ecosystem != null && activeEcosystems.contains(ecosystem)) {
                    continue;
                }
                tabsByMod.computeIfAbsent(id.getNamespace(), key -> new ArrayList<>()).add(tab);
            }

            for (Map.Entry<String, List<CreativeModeTab>> entry : tabsByMod.entrySet()) {
                String modId = entry.getKey();
                List<CreativeModeTab> tabs = entry.getValue();
                ModFileLocator.ModMeta meta = metaCache.getOrDefault(modId, ModFileLocator.ModMeta.empty(modId));

                Optional<ModrinthCategory> consensus;
                if (tabs.size() == 1) {
                    CreativeModeTab onlyTab = tabs.get(0);
                    consensus = NaiveBayesTabClassifier.classify(onlyTab, modTabIds.get(onlyTab), meta,
                            ModrinthTagResolver.ModrinthProjectTags.EMPTY);
                } else {
                    Map<ModrinthCategory, Double> combined = new EnumMap<>(ModrinthCategory.class);
                    int scoredTabs = 0;
                    for (CreativeModeTab tab : tabs) {
                        Map<ModrinthCategory, Double> scores = NaiveBayesTabClassifier.scoreAll(
                                tab, modTabIds.get(tab), meta, ModrinthTagResolver.ModrinthProjectTags.EMPTY);
                        if (!scores.isEmpty()) {
                            scoredTabs++;
                            for (Map.Entry<ModrinthCategory, Double> score : scores.entrySet()) {
                                combined.merge(score.getKey(), score.getValue(), Double::sum);
                            }
                        }
                    }
                    if (scoredTabs > 0) {
                        for (Map.Entry<ModrinthCategory, Double> score : combined.entrySet()) {
                            score.setValue(score.getValue() / scoredTabs);
                        }
                    }
                    consensus = NaiveBayesTabClassifier.pickBestFromScores(combined);
                }

                List<ResourceLocation> target = consensus
                        .map(found -> classifiedTabs.computeIfAbsent(found, key -> new ArrayList<>()))
                        .orElse(miscTabs);
                for (CreativeModeTab tab : tabs) {
                    target.add(modTabIds.get(tab));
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

        // Popular mod ecosystem groups (only created when matched)
        for (ModEcosystem ecosystem : ModEcosystem.values()) {
            if (activeEcosystems.contains(ecosystem)) {
                List<ResourceLocation> tabs = ecosystemCandidates.get(ecosystem);
                if (tabs != null && !tabs.isEmpty()) {
                    defaults.add(ecosystem.createGroup(tabs));
                }
            }
        }

        // Category groups (only created when at least one tab classifies into that category)
        for (ModrinthCategory category : ModrinthCategory.values()) {
            List<ResourceLocation> tabs = classifiedTabs.get(category);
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

        List<ResourceLocation> uniqueHidden = new ArrayList<>();
        for (ResourceLocation tabId : hiddenTabs) {
            if (isStaleCustomTabId(tabId)) {
                changed = true;
                continue;
            }
            if (assigned.add(tabId)) {
                uniqueHidden.add(tabId);
            } else {
                changed = true;
            }
        }
        if (uniqueHidden.size() != hiddenTabs.size()) {
            hiddenTabs.clear();
            hiddenTabs.addAll(uniqueHidden);
        }

        for (TabGroup group : groups) {
            List<ResourceLocation> unique = new ArrayList<>();
            for (ResourceLocation tabId : group.tabs()) {
                if (isStaleCustomTabId(tabId)) {
                    changed = true;
                    continue;
                }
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

        TabGroup fallbackGroup = findGroup(MISC_GROUP_ID).orElseGet(() -> groups.get(groups.size() - 1));
        TabGroup vanillaGroup = findGroup(VANILLA_GROUP_ID).orElse(fallbackGroup);

        // Track newly installed mod tabs separately so we can prompt or notify the player
        List<ResourceLocation> newlyDiscoveredModTabs = new ArrayList<>();
        for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
            if (isSpecialTab(tab)) {
                continue;
            }
            Optional<ResourceLocation> tabId = RegistryCompat.getTabId(tab);
            if (tabId.isEmpty() || assigned.contains(tabId.get())) {
                continue;
            }
            ResourceLocation id = tabId.get();
            if ("minecraft".equals(id.getNamespace())) {
                vanillaGroup.tabs().add(id);
                assigned.add(id);
                changed = true;
            } else if (!pendingNewModTabs.contains(id)) {
                newlyDiscoveredModTabs.add(id);
                assigned.add(id);
            }
        }

        if (!newlyDiscoveredModTabs.isEmpty()) {
            if (askToSortNewMods) {
                pendingNewModTabs.addAll(newlyDiscoveredModTabs);
            } else {
                Set<String> newModIds = new HashSet<>();
                for (ResourceLocation id : newlyDiscoveredModTabs) {
                    fallbackGroup.tabs().add(id);
                    newModIds.add(id.getNamespace());
                }
                if (!newModIds.isEmpty()) {
                    pendingNewModCallouts.merge(fallbackGroup.id(), newModIds.size(), Integer::sum);
                }
                changed = true;
            }
        }

        // Any custom tab not assigned to a group or hidden goes to the fallback group
        for (CustomTab custom : customTabs) {
            if (assigned.add(custom.id())) {
                fallbackGroup.tabs().add(custom.id());
                changed = true;
            }
        }

        if (changed) {
            save();
        }
    }

    private boolean isStaleCustomTabId(ResourceLocation tabId) {
        return TabAssembler.MOD_ID.equals(tabId.getNamespace())
                && tabId.getPath().startsWith("custom_")
                && !runtimeCustomTabs.containsKey(tabId);
    }

    public void rebuildRuntimeCustomTabs() {
        runtimeCustomTabs.clear();
        runtimeCustomTabIds.clear();
        runtimeCustomTabDefs.clear();
        runtimeCustomTabCategories.clear();
        for (CustomTab custom : customTabs) {
            Set<Integer> collapsed = collapsedCustomCategories.get(custom.id());
            if (collapsed != null) {
                collapsed.removeIf(idx -> idx < 0 || idx >= custom.entries().size()
                        || !custom.entries().get(idx).isCategory());
            }
            CustomTab.ResolvedGrid grid = custom.resolveGrid(collapsed != null ? collapsed : Set.of());
            CreativeModeTab built = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(custom.displayName())
                    .icon(custom::iconStack)
                    .build();
            CreativeModeTabAccessor accessor = (CreativeModeTabAccessor) built;
            accessor.tab_assembler$setDisplayItems(grid.displayItems());
            accessor.tab_assembler$setDisplayItemsSearchTab(Set.of());
            //? if fabric && >=26.1 {
            /*((FabricCreativeModeTabImpl) built).fabric_setPage(0);
            *///?} elif fabric && >=1.21 {
            ((FabricItemGroupImpl) built).fabric_setPage(0);
            //?} elif fabric {
            /*((FabricItemGroup) built).setPage(0);
            *///?}
            runtimeCustomTabs.put(custom.id(), built);
            runtimeCustomTabIds.put(built, custom.id());
            runtimeCustomTabDefs.put(built, custom);
            runtimeCustomTabCategories.put(built, grid.categoryRows());
        }
    }

    public Map<Integer, CustomTab.CategoryHeader> customTabCategoryRows(@Nullable CreativeModeTab tab) {
        if (tab == null) {
            return Map.of();
        }
        return runtimeCustomTabCategories.getOrDefault(tab, Map.of());
    }

    public boolean toggleCustomTabCategoryCollapsed(CreativeModeTab tab, int entryIndex) {
        CustomTab def = runtimeCustomTabDefs.get(tab);
        if (def == null || entryIndex < 0 || entryIndex >= def.entries().size()
                || !def.entries().get(entryIndex).isCategory()) {
            return false;
        }
        Set<Integer> collapsed = collapsedCustomCategories.computeIfAbsent(def.id(), key -> new HashSet<>());
        if (!collapsed.add(entryIndex)) {
            collapsed.remove(entryIndex);
        }
        CustomTab.ResolvedGrid grid = def.resolveGrid(collapsed);
        ((CreativeModeTabAccessor) tab).tab_assembler$setDisplayItems(grid.displayItems());
        runtimeCustomTabCategories.put(tab, grid.categoryRows());
        return true;
    }

    public Optional<CreativeModeTab> findCustomTab(ResourceLocation id) {
        return Optional.ofNullable(runtimeCustomTabs.get(id));
    }

    public Optional<ResourceLocation> findCustomTabId(CreativeModeTab tab) {
        return Optional.ofNullable(runtimeCustomTabIds.get(tab));
    }

    public List<CustomTab> copyCustomTabsForEditing() {
        ensureLoaded();
        List<CustomTab> copy = new ArrayList<>(customTabs.size());
        for (CustomTab customTab : customTabs) {
            copy.add(customTab.copy());
        }
        return copy;
    }

    public ResourceLocation nextUniqueCustomTabId(List<CustomTab> currentCustomTabs) {
        Set<ResourceLocation> used = new HashSet<>();
        for (CustomTab customTab : currentCustomTabs) {
            used.add(customTab.id());
        }
        int number = 1;
        while (true) {
            ResourceLocation candidate = TabAssembler.id("custom_" + number);
            if (!used.contains(candidate)) {
                return candidate;
            }
            number++;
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

    public List<ResourceLocation> copyHiddenTabsForEditing() {
        ensureLoaded();
        return new ArrayList<>(hiddenTabs);
    }

    public boolean isTabHidden(CreativeModeTab tab) {
        if (isSpecialTab(tab)) {
            return false;
        }
        return RegistryCompat.getTabId(tab).filter(this::isTabHidden).isPresent();
    }

    public boolean isTabHidden(ResourceLocation tabId) {
        ensureLoaded();
        return hiddenTabs.contains(tabId);
    }

    public Optional<CreativeModeTab> firstVisibleTab() {
        for (TabGroup group : groups()) {
            Optional<CreativeModeTab> preferred = preferredTabForGroup(group);
            if (preferred.isPresent()) {
                return preferred;
            }
        }
        return Optional.empty();
    }

    public void applyEditedGroups(List<TabGroup> edited, List<ResourceLocation> editedHidden,
                                  List<CustomTab> editedCustomTabs) {
        userEdited = true;
        customTabs.clear();
        for (CustomTab customTab : editedCustomTabs) {
            customTabs.add(customTab.copy());
        }
        rebuildRuntimeCustomTabs();

        groups.clear();
        for (TabGroup group : edited) {
            groups.add(group.copy());
        }
        if (groups.isEmpty()) {
            groups.addAll(createDefaultGroups());
        }
        hiddenTabs.clear();
        hiddenTabs.addAll(editedHidden);
        initialized = true;
        reconcileWithActiveTabs();
        closeMissingOpenGroup();
        groupPage = 0;
        tabPage = 0;
        save();
    }

    public void save() {
        TabGroupConfig.save(new TabGroupConfig(
                List.copyOf(groups),
                List.copyOf(hiddenTabs),
                List.copyOf(customTabs),
                animations,
                soberTabs,
                returnToGroupsOnOpen,
                askToSortNewMods,
                recognitionAlgorithm
        ));
    }

    public RecognitionAlgorithm recognitionAlgorithm() {
        ensureLoaded();
        return recognitionAlgorithm;
    }

    public void setRecognitionAlgorithm(RecognitionAlgorithm recognitionAlgorithm) {
        ensureLoaded();
        if (this.recognitionAlgorithm != recognitionAlgorithm) {
            this.recognitionAlgorithm = recognitionAlgorithm;
            save();
        }
    }

    public boolean animationsEnabled() {
        ensureLoaded();
        return animations;
    }

    public void setAnimationsEnabled(boolean animations) {
        ensureLoaded();
        if (this.animations != animations) {
            this.animations = animations;
            save();
        }
    }

    public boolean soberTabsEnabled() {
        ensureLoaded();
        return soberTabs;
    }

    public void setSoberTabsEnabled(boolean soberTabs) {
        ensureLoaded();
        if (this.soberTabs != soberTabs) {
            this.soberTabs = soberTabs;
            save();
        }
    }

    public boolean returnToGroupsOnOpen() {
        ensureLoaded();
        return returnToGroupsOnOpen;
    }

    public void setReturnToGroupsOnOpen(boolean returnToGroupsOnOpen) {
        ensureLoaded();
        if (this.returnToGroupsOnOpen != returnToGroupsOnOpen) {
            this.returnToGroupsOnOpen = returnToGroupsOnOpen;
            save();
        }
    }

    public boolean askToSortNewMods() {
        ensureLoaded();
        return askToSortNewMods;
    }

    public void setAskToSortNewMods(boolean askToSortNewMods) {
        ensureLoaded();
        if (this.askToSortNewMods != askToSortNewMods) {
            this.askToSortNewMods = askToSortNewMods;
            if (!askToSortNewMods && !pendingNewModTabs.isEmpty()) {
                putPendingNewModsInMisc();
            } else {
                save();
            }
        }
    }

    public boolean hasPendingNewModTabs() {
        return !pendingNewModTabs.isEmpty();
    }

    public int pendingNewModCount() {
        Set<String> modIds = new HashSet<>();
        for (ResourceLocation id : pendingNewModTabs) {
            modIds.add(id.getNamespace());
        }
        return modIds.size();
    }

    public Map<String, Integer> consumePendingNewModCallouts() {
        if (pendingNewModCallouts.isEmpty()) {
            return Map.of();
        }
        Map<String, Integer> copy = new LinkedHashMap<>(pendingNewModCallouts);
        pendingNewModCallouts.clear();
        return copy;
    }

    public void putPendingNewModsInMisc() {
        if (pendingNewModTabs.isEmpty()) {
            return;
        }
        List<ResourceLocation> toAdd = new ArrayList<>(pendingNewModTabs);
        pendingNewModTabs.clear();
        TabGroup fallbackGroup = findGroup(MISC_GROUP_ID).orElseGet(() -> groups.get(groups.size() - 1));
        Set<String> addedMods = new HashSet<>();
        for (ResourceLocation id : toAdd) {
            if (!fallbackGroup.tabs().contains(id) && !hiddenTabs.contains(id)) {
                fallbackGroup.tabs().add(id);
                addedMods.add(id.getNamespace());
            }
        }
        if (!addedMods.isEmpty()) {
            pendingNewModCallouts.merge(fallbackGroup.id(), addedMods.size(), Integer::sum);
        }
        save();
    }

    public void autoSortPendingNewModsAsync(Runnable onComplete) {
        if (pendingNewModTabs.isEmpty()) {
            onComplete.run();
            return;
        }
        List<ResourceLocation> toSort = new ArrayList<>(pendingNewModTabs);
        pendingNewModTabs.clear();
        if (recognitionAlgorithm == RecognitionAlgorithm.MODRINTH) {
            Set<String> modIds = new HashSet<>();
            for (ResourceLocation id : toSort) {
                modIds.add(id.getNamespace());
            }
            ModrinthTagResolver.resolveAsync(modIds).thenAccept(resolved ->
                    Minecraft.getInstance().execute(() -> {
                        applyAutoSortNewMods(toSort, resolved);
                        onComplete.run();
                    }));
            return;
        }
        applyAutoSortNewMods(toSort, Map.of());
        onComplete.run();
    }

    private void applyAutoSortNewMods(List<ResourceLocation> tabIds,
                                      Map<String, ModrinthTagResolver.ModrinthProjectTags> modrinthTags) {
        if (tabIds.isEmpty()) {
            return;
        }
        if (groups.isEmpty()) {
            groups.addAll(createDefaultGroups());
        }

        List<CreativeModeTab> modTabs = new ArrayList<>();
        Map<CreativeModeTab, ResourceLocation> modTabIds = new IdentityHashMap<>();
        Map<String, ModFileLocator.ModMeta> metaCache = new HashMap<>();

        for (ResourceLocation id : tabIds) {
            RegistryCompat.getTab(id).ifPresent(tab -> {
                modTabs.add(tab);
                modTabIds.put(tab, id);
                metaCache.computeIfAbsent(id.getNamespace(), ModFileLocator::readModMeta);
            });
        }

        Map<String, Set<String>> addedModsByGroup = new LinkedHashMap<>();

        // Pass 1: Match popular mod ecosystems (reuse existing ecosystem group or create if threshold met)
        Map<ModEcosystem, List<ResourceLocation>> ecosystemCandidates = new EnumMap<>(ModEcosystem.class);
        Map<ResourceLocation, ModEcosystem> tabToEcosystem = new HashMap<>();
        for (CreativeModeTab tab : modTabs) {
            ResourceLocation id = modTabIds.get(tab);
            ModFileLocator.ModMeta meta = metaCache.getOrDefault(id.getNamespace(), ModFileLocator.ModMeta.empty(id.getNamespace()));
            ModEcosystem.detect(id.getNamespace(), meta, tab.getDisplayName().getString()).ifPresent(ecosystem -> {
                ecosystemCandidates.computeIfAbsent(ecosystem, key -> new ArrayList<>()).add(id);
                tabToEcosystem.put(id, ecosystem);
            });
        }

        Set<ModEcosystem> activeEcosystems = new HashSet<>();
        for (Map.Entry<ModEcosystem, List<ResourceLocation>> entry : ecosystemCandidates.entrySet()) {
            ModEcosystem eco = entry.getKey();
            if (findGroup(eco.groupId()).isPresent() || entry.getValue().size() >= eco.minTabsToCreate()) {
                activeEcosystems.add(eco);
            }
        }

        for (ModEcosystem ecosystem : ModEcosystem.values()) {
            if (!activeEcosystems.contains(ecosystem)) {
                continue;
            }
            List<ResourceLocation> tabs = ecosystemCandidates.get(ecosystem);
            if (tabs == null || tabs.isEmpty()) {
                continue;
            }
            TabGroup target = findGroup(ecosystem.groupId()).orElseGet(() -> {
                TabGroup created = ecosystem.createGroup(new ArrayList<>());
                insertGroupBeforeMisc(created);
                return created;
            });
            addTabsAndTrackMods(target, tabs, addedModsByGroup);
        }

        // Pass 2: Classify remaining tabs by Modrinth category or Naive Bayes consensus
        Map<ModrinthCategory, List<ResourceLocation>> classifiedTabs = new EnumMap<>(ModrinthCategory.class);
        List<ResourceLocation> miscTabs = new ArrayList<>();

        if (recognitionAlgorithm == RecognitionAlgorithm.MODRINTH) {
            for (CreativeModeTab tab : modTabs) {
                ResourceLocation id = modTabIds.get(tab);
                ModEcosystem ecosystem = tabToEcosystem.get(id);
                if (ecosystem != null && activeEcosystems.contains(ecosystem)) {
                    continue;
                }
                Optional<ModrinthCategory> category = ModrinthCategory.pickBest(
                        modrinthTags.getOrDefault(id.getNamespace(), ModrinthTagResolver.ModrinthProjectTags.EMPTY));
                category.map(found -> classifiedTabs.computeIfAbsent(found, key -> new ArrayList<>()))
                        .orElse(miscTabs)
                        .add(id);
            }
        } else {
            Map<String, List<CreativeModeTab>> tabsByMod = new LinkedHashMap<>();
            for (CreativeModeTab tab : modTabs) {
                ResourceLocation id = modTabIds.get(tab);
                ModEcosystem ecosystem = tabToEcosystem.get(id);
                if (ecosystem != null && activeEcosystems.contains(ecosystem)) {
                    continue;
                }
                tabsByMod.computeIfAbsent(id.getNamespace(), key -> new ArrayList<>()).add(tab);
            }

            for (Map.Entry<String, List<CreativeModeTab>> entry : tabsByMod.entrySet()) {
                String modId = entry.getKey();
                List<CreativeModeTab> tabs = entry.getValue();
                ModFileLocator.ModMeta meta = metaCache.getOrDefault(modId, ModFileLocator.ModMeta.empty(modId));

                Optional<ModrinthCategory> consensus;
                if (tabs.size() == 1) {
                    CreativeModeTab onlyTab = tabs.get(0);
                    consensus = NaiveBayesTabClassifier.classify(onlyTab, modTabIds.get(onlyTab), meta,
                            ModrinthTagResolver.ModrinthProjectTags.EMPTY);
                } else {
                    Map<ModrinthCategory, Double> combined = new EnumMap<>(ModrinthCategory.class);
                    int scoredTabs = 0;
                    for (CreativeModeTab tab : tabs) {
                        Map<ModrinthCategory, Double> scores = NaiveBayesTabClassifier.scoreAll(
                                tab, modTabIds.get(tab), meta, ModrinthTagResolver.ModrinthProjectTags.EMPTY);
                        if (!scores.isEmpty()) {
                            scoredTabs++;
                            for (Map.Entry<ModrinthCategory, Double> score : scores.entrySet()) {
                                combined.merge(score.getKey(), score.getValue(), Double::sum);
                            }
                        }
                    }
                    if (scoredTabs > 0) {
                        for (Map.Entry<ModrinthCategory, Double> score : combined.entrySet()) {
                            score.setValue(score.getValue() / scoredTabs);
                        }
                    }
                    consensus = NaiveBayesTabClassifier.pickBestFromScores(combined);
                }

                List<ResourceLocation> target = consensus
                        .map(found -> classifiedTabs.computeIfAbsent(found, key -> new ArrayList<>()))
                        .orElse(miscTabs);
                for (CreativeModeTab tab : tabs) {
                    target.add(modTabIds.get(tab));
                }
            }
        }

        for (ModrinthCategory category : ModrinthCategory.values()) {
            List<ResourceLocation> tabs = classifiedTabs.get(category);
            if (tabs == null || tabs.isEmpty()) {
                continue;
            }
            TabGroup target = findGroup(category.groupId()).orElseGet(() -> {
                TabGroup created = category.createGroup(new ArrayList<>());
                insertGroupBeforeMisc(created);
                return created;
            });
            addTabsAndTrackMods(target, tabs, addedModsByGroup);
        }

        if (!miscTabs.isEmpty()) {
            TabGroup fallbackGroup = findGroup(MISC_GROUP_ID).orElseGet(() -> groups.get(groups.size() - 1));
            addTabsAndTrackMods(fallbackGroup, miscTabs, addedModsByGroup);
        }

        for (Map.Entry<String, Set<String>> entry : addedModsByGroup.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                pendingNewModCallouts.merge(entry.getKey(), entry.getValue().size(), Integer::sum);
            }
        }
        save();
    }

    private void insertGroupBeforeMisc(TabGroup created) {
        for (int i = 0; i < groups.size(); i++) {
            if (MISC_GROUP_ID.equals(groups.get(i).id())) {
                groups.add(i, created);
                return;
            }
        }
        groups.add(created);
    }

    private void addTabsAndTrackMods(TabGroup group, List<ResourceLocation> tabs,
                                     Map<String, Set<String>> addedModsByGroup) {
        Set<String> modSet = addedModsByGroup.computeIfAbsent(group.id(), key -> new HashSet<>());
        for (ResourceLocation id : tabs) {
            if (!group.tabs().contains(id) && !hiddenTabs.contains(id)) {
                group.tabs().add(id);
                modSet.add(id.getNamespace());
            }
        }
    }

    public Optional<TabGroup> findGroup(String id) {
        for (TabGroup group : groups) {
            if (group.id().equals(id)) {
                return Optional.of(group);
            }
        }
        return Optional.empty();
    }

    public Optional<TabGroup> findGroupContaining(CreativeModeTab tab) {
        Optional<ResourceLocation> id = RegistryCompat.getTabId(tab);
        if (id.isEmpty()) {
            return Optional.empty();
        }
        for (TabGroup group : groups()) {
            if (group.tabs().contains(id.get())) {
                return Optional.of(group);
            }
        }
        return Optional.empty();
    }

    public List<CreativeModeTab> visibleTabsInGroup(TabGroup group) {
        List<CreativeModeTab> activeTabs = CreativeModeTabs.tabs();
        Set<CreativeModeTab> activeSet = new HashSet<>(activeTabs);
        activeSet.addAll(runtimeCustomTabs.values());
        List<CreativeModeTab> result = new ArrayList<>();
        for (ResourceLocation tabId : group.tabs()) {
            RegistryCompat.getTab(tabId)
                    .filter(tab -> !isSpecialTab(tab) && activeSet.contains(tab))
                    .ifPresent(result::add);
        }
        return result;
    }

    public Optional<TabGroup> openGroup() {
        closeMissingOpenGroup();
        return openGroupId == null ? Optional.empty() : findGroup(openGroupId);
    }

    private void closeMissingOpenGroup() {
        if (openGroupId != null && findGroup(openGroupId).isEmpty()) {
            openGroupId = null;
        }
    }

    public void openGroup(TabGroup group) {
        this.openGroupId = group.id();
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
        RegistryCompat.getTabId(tab).ifPresent(tabId ->
                findGroupContaining(tab).ifPresent(owner -> lastTabPerGroup.put(owner.id(), tabId)));
    }

    public Optional<CreativeModeTab> preferredTabForGroup(TabGroup group) {
        List<CreativeModeTab> visible = visibleTabsInGroup(group);
        return Optional.ofNullable(lastTabPerGroup.get(group.id()))
                .flatMap(RegistryCompat::getTab)
                .filter(visible::contains)
                .or(() -> visible.stream().findFirst());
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
        for (TabGroup group : currentGroups) {
            used.add(group.id());
        }
        int number = 1;
        while (used.contains("group_" + number)) {
            number++;
        }
        return "group_" + number;
    }
}
