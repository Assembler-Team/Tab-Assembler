package net.to0pa.tab_assembler.client.data;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Popular mod ecosystems (base mod + addons). Each group is only created on initial setup
 * when installed mods match it (always for Create, or when 2+ tabs belong to another ecosystem).
 */
public enum ModEcosystem {
    CREATE(
            "create", "Create", "create:cogwheel", "minecraft:clock", 0xC89B54, 1,
            Set.of("create"),
            Set.of("create", "copycats", "bits_n_bobs", "railways", "escalated", "dndecor", "pipeorgans",
                    "aeronautics", "aeroworks", "gnkinetics", "linearbearing", "struts", "createdeco",
                    "createaddition", "createbigcannons", "createrailwaysnavigator", "createoreexcavation",
                    "createsifter", "createlowheated", "interiors", "sliceanddice", "bellsandwhistles",
                    "steam_rails", "tfmg", "destroy", "dreamsanddesires", "create_connected", "create_sa",
                    "create_bb", "create_central_kitchen", "create_confectionery", "create_enchantment_industry",
                    "create_integrated_farming", "create_dragons_plus", "create_access_denied"),
            List.of("create_", "create:", "create ")
    ),
    FARMERS_DELIGHT(
            "farmers_delight", "Farmer's Delight", "farmersdelight:skillet", "minecraft:golden_carrot", 0xB8622A, 2,
            Set.of("farmersdelight"),
            Set.of("farmersdelight", "farmersrespite", "brewinandchewin", "endersdelight", "mynethersdelight",
                    "nethersdelight", "oceansdelight", "culturaldelights", "chefsdelight", "corn_delight",
                    "ends_delight", "crabbersdelight", "largemeals", "festive_delight", "miners_delight",
                    "vintagedelight", "rusticdelight", "delightful", "barbequesdelight", "twilightdelight"),
            List.of("farmersdelight", "farmer's delight")
    ),
    AE2(
            "ae2", "Applied Energistics", "ae2:controller", "minecraft:ender_chest", 0x5E4FA2, 2,
            Set.of("ae2", "appliedenergistics2"),
            Set.of("ae2", "appliedenergistics2", "appmek", "appbot", "appflux", "megacells",
                    "expatternprovider", "extendedae", "advanced_ae", "aeinfinitybooster", "ae2wtlib",
                    "merequester", "polyeng", "arseng", "appliedcooking"),
            List.of("ae2", "applied energistics")
    ),
    MEKANISM(
            "mekanism", "Mekanism", "mekanism:atomic_disassembler", "minecraft:iron_block", 0x3E7B8C, 2,
            Set.of("mekanism"),
            Set.of("mekanism", "mekanismgenerators", "mekanismtools", "mekanismadditions",
                    "mekaweapons", "moremekanismprocessing", "evolvedmekanism", "mekmm"),
            List.of("mekanism")
    ),
    BOTANIA(
            "botania", "Botania", "botania:lexicon", "minecraft:blue_orchid", 0x3CA370, 2,
            Set.of("botania"),
            Set.of("botania", "mythicbotany", "botanicalmachinery", "extrabotany", "aiotbotania",
                    "botanicpledge", "botanicalextramachinery"),
            List.of("botania")
    ),
    ARS_NOUVEAU(
            "ars_nouveau", "Ars Nouveau", "ars_nouveau:novice_spell_book", "minecraft:enchanted_book", 0x8A4FFF, 2,
            Set.of("ars_nouveau"),
            Set.of("ars_nouveau", "ars_elemental", "ars_creo", "ars_additions", "ars_instrumentum",
                    "ars_scalaes", "ars_ocultas", "ars_technica", "ars_artifice", "toomanyglyphs"),
            List.of("ars_", "ars nouveau")
    ),
    THERMAL(
            "thermal", "Thermal", "thermal:wrench", "minecraft:blaze_powder", 0xC7502E, 2,
            Set.of("thermal"),
            Set.of("thermal", "thermal_foundation", "thermal_expansion", "thermal_cultivation",
                    "thermal_innovation", "thermal_locomotion", "thermal_dynamics", "thermal_integration",
                    "thermal_endergy", "thermal_extra", "thermal_and_space"),
            List.of("thermal_", "thermal ")
    ),
    IMMERSIVE_ENGINEERING(
            "immersive_engineering", "Immersive Engineering", "immersiveengineering:hammer", "minecraft:copper_ingot", 0x8C5A3C, 2,
            Set.of("immersiveengineering"),
            Set.of("immersiveengineering", "immersivepetroleum", "immersiveposts",
                    "immersiveindustry", "immersivegeology", "immersivedecor"),
            List.of("immersiveengineering", "immersive engineering")
    ),
    TINKERS(
            "tinkers", "Tinkers' Construct", "tconstruct:seared_brick", "minecraft:anvil", 0x5E6673, 2,
            Set.of("tconstruct"),
            Set.of("tconstruct", "tcintegrations", "tinkerscalibration", "materialis",
                    "constructsarmory", "ticex", "sakuratinker", "tinkers_thinking"),
            List.of("tconstruct", "tinkers'", "tinkers ")
    ),
    REFINED_STORAGE(
            "refined_storage", "Refined Storage", "refinedstorage:controller", "minecraft:chest", 0x3A86C8, 2,
            Set.of("refinedstorage"),
            Set.of("refinedstorage", "refinedstorageaddons", "rsrequestify", "rsinfinitybooster",
                    "extrastorage", "extradisks", "rebornstorage", "cabletiers"),
            List.of("refinedstorage", "refined storage")
    ),
    IRONS_SPELLS(
            "irons_spells", "Iron's Spells", "irons_spellbooks:iron_spell_book", "minecraft:amethyst_shard", 0x7B3FA0, 2,
            Set.of("irons_spellbooks"),
            Set.of("irons_spellbooks", "cataclysm_spellbooks", "alshanex_familiars", "traveloptics",
                    "gtbcs_geomancy_plus", "ender_spellbooks", "discerning_the_eldritch"),
            List.of("irons_spellbooks", "iron's spells")
    ),
    COBBLEMON(
            "cobblemon", "Cobblemon", "cobblemon:poke_ball", "minecraft:snowball", 0xD63E3E, 2,
            Set.of("cobblemon"),
            Set.of("cobblemon", "mega_showdown", "rctmod", "cobblepedia", "cobbleloots",
                    "cobblefurnies", "cobblemonintegrations", "cobblemon_armory"),
            List.of("cobblemon", "cobble")
    ),
    FTB(
            "ftb", "FTB", "ftbquests:book", "minecraft:book", 0x2E74B5, 2,
            Set.of("ftbquests", "ftblibrary"),
            Set.of("ftbquests", "ftbchunks", "ftbteams", "ftbessentials", "ftbranks", "ftblibrary",
                    "ftbultimine", "ftbfiltersystem", "ftbxmodcompat", "extraquests"),
            List.of("ftb")
    ),
    AD_ASTRA(
            "ad_astra", "Ad Astra", "ad_astra:tier_1_rocket", "minecraft:firework_rocket", 0x3E4C7A, 2,
            Set.of("ad_astra"),
            Set.of("ad_astra", "ad_extendra", "ad_astra_giselle_addon", "ad_astra_rocketed"),
            List.of("ad_astra", "ad astra")
    ),
    MACAWS(
            "macaws", "Macaw's", "mcwfurnitures:oak_chair", "minecraft:oak_stairs", 0x9E6B43, 2,
            Set.of(),
            Set.of("mcwbridges", "mcwdoors", "mcwfences", "mcwfurnitures", "mcwlights", "mcwpaintings",
                    "mcwpaths", "mcwroofs", "mcwtrpdoors", "mcwwindows", "mcwstairs", "mcwholidays"),
            List.of("mcw", "macaw's")
    ),
    SUPPLEMENTARIES(
            "supplementaries", "Supplementaries", "supplementaries:globe", "minecraft:lantern", 0xC48A3A, 2,
            Set.of("supplementaries"),
            Set.of("supplementaries", "suppsquared", "amendments"),
            List.of("supplementaries")
    ),
    ASSEMBLER(
            "assembler", "Assembler", "npc_assembler:npc_wand", "minecraft:command_block", 0xDB3100, 2,
            Set.of("npc_assembler"),
            Set.of("npc_assembler", "npc_assembler_ftb", "npc_assembler_ai", "npc_assembler_cobblemon"),
            List.of("npc_assembler")
    );

    private final String key;
    private final String fallbackName;
    private final String preferredIcon;
    private final String fallbackIcon;
    private final int color;
    private final int minTabsToCreate;
    private final Set<String> requiredDepIds;
    private final Set<String> knownModIds;
    private final List<String> prefixes;

    ModEcosystem(String key, String fallbackName, String preferredIcon, String fallbackIcon, int color,
                 int minTabsToCreate, Set<String> requiredDepIds, Set<String> knownModIds, List<String> prefixes) {
        this.key = key;
        this.fallbackName = fallbackName;
        this.preferredIcon = preferredIcon;
        this.fallbackIcon = fallbackIcon;
        this.color = color;
        this.minTabsToCreate = minTabsToCreate;
        this.requiredDepIds = requiredDepIds;
        this.knownModIds = knownModIds;
        this.prefixes = prefixes;
    }

    public String groupId() {
        return "ecosystem_" + key;
    }

    public int minTabsToCreate() {
        return minTabsToCreate;
    }

    public String displayName() {
        String langKey = "tab_assembler.group.ecosystem." + key;
        return I18n.exists(langKey) ? I18n.get(langKey) : fallbackName;
    }

    public ResourceLocation resolveIconItem() {
        ResourceLocation preferred = RegistryCompat.parseId(preferredIcon);
        if (preferred != null && RegistryCompat.itemExists(preferred)) {
            return preferred;
        }
        ResourceLocation fallback = RegistryCompat.parseId(fallbackIcon);
        return fallback != null ? fallback : TabGroup.DEFAULT_MISC_ICON;
    }

    public TabGroup createGroup(List<ResourceLocation> tabs) {
        return new TabGroup(groupId(), displayName(), resolveIconItem(), color, tabs);
    }

    public boolean matches(String modId, ModFileLocator.ModMeta meta, String tabDisplayName) {
        String lowerId = modId.toLowerCase(Locale.ROOT);
        if (knownModIds.contains(lowerId)) {
            return true;
        }
        for (String reqDep : requiredDepIds) {
            if (meta.requiredDeps().contains(reqDep)) {
                return true;
            }
        }
        String lowerName = meta.displayName().toLowerCase(Locale.ROOT);
        String lowerTab = tabDisplayName.toLowerCase(Locale.ROOT);
        for (String prefix : prefixes) {
            if (lowerId.startsWith(prefix) || lowerName.startsWith(prefix) || lowerTab.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    public static @Nullable ModEcosystem detect(String modId, ModFileLocator.ModMeta meta, String tabDisplayName) {
        for (ModEcosystem eco : values()) {
            if (eco.matches(modId, meta, tabDisplayName)) {
                return eco;
            }
        }
        return null;
    }
}
