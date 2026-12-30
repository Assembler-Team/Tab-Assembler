package net.to0pa.tab_assembler.client.data;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Lightweight, pure-Java Multinomial Naive Bayes classifier with Laplace smoothing.
 * Combines tab title/ID tokens, mod metadata (name + description), sampled tab item contents,
 * and Modrinth primary/additional tags to sort creative tabs accurately in <1ms on any CPU.
 */
public final class NaiveBayesTabClassifier {
    private static final double LAPLACE_ALPHA = 1.0;
    private static final double MIN_LOG_GAIN = 0.85;
    private static final int MAX_SAMPLED_ITEMS = 256;

    // Signal feature keys emitted from tab item inspection & Modrinth tags
    private static final String SIG_WORLDGEN_HIGH = "sig:worldgen_high";
    private static final String SIG_WORLDGEN_MED = "sig:worldgen_med";
    private static final String SIG_MOSTLY_BLOCKS = "sig:mostly_blocks";
    private static final String SIG_FOOD_DOMINANT = "sig:food_dominant";
    private static final String SIG_FOOD_MED = "sig:food_med";
    private static final String SIG_MOBS_HIGH = "sig:mobs_high";
    private static final String SIG_MOBS_MED = "sig:mobs_med";
    private static final String SIG_EQUIP_HIGH = "sig:equip_high";
    private static final String SIG_EQUIP_MED = "sig:equip_med";
    private static final String SIG_DECOR_HIGH = "sig:decor_high";
    private static final String SIG_DECOR_MED = "sig:decor_med";
    private static final String SIG_TECH_HIGH = "sig:tech_high";
    private static final String SIG_MAGIC_HIGH = "sig:magic_high";
    private static final String SIG_STORAGE_HIGH = "sig:storage_high";
    private static final String SIG_TRANSPORT_HIGH = "sig:transport_high";

    private static final Set<String> WORLDGEN_ITEM_STEMS = Set.of(
            "log", "wood", "leaves", "leaf", "sapling", "ore", "flower", "grass", "dirt", "soil",
            "stone", "rock", "sand", "gravel", "moss", "vine", "vines", "mushroom", "fungus", "coral",
            "kelp", "fern", "bush", "reed", "cactus", "blossom", "petal", "sprout", "root", "roots",
            "mycelium", "netherrack", "nylium", "basalt", "slate", "shale", "limestone", "marble",
            "granite", "diorite", "andesite", "clay", "mud", "ice", "snow", "foliage", "branch",
            "bark", "pebble", "boulder", "stalactite", "stalagmite", "geode", "deepslate", "tuff",
            "turf", "podzol", "peat", "silt", "loam", "lichen", "shrub", "clover", "bramble", "ivy",
            "bamboo", "palm", "pine", "maple", "willow", "cypress", "redwood", "cedar", "mahogany",
            "ebony", "baobab", "jacaranda", "aspen", "fir", "larch", "beech", "walnut", "chestnut"
    );

    private static final Set<String> DECOR_ITEM_STEMS = Set.of(
            "chair", "table", "stool", "bench", "sofa", "couch", "cabinet", "shelf", "bookshelf",
            "lamp", "lantern", "chandelier", "candle", "curtain", "carpet", "rug", "vase", "pot",
            "plush", "plushie", "statue", "banner", "frame", "painting", "window", "shutter", "roof",
            "railing", "balustrade", "clock", "mailbox", "bed", "hammock", "sleeping",
            "desk", "counter", "sink", "mirror", "awning", "cushion", "pillow", "wreath", "garland",
            "fireplace", "chimney", "chimneys", "shingle", "shingles", "trim", "molding", "wallpaper",
            "parquet", "mosaic", "lattice", "trellis", "hedge", "brazier", "candelabra", "figurine"
    );

    // Generic architectural variants (stairs, slabs, bricks, etc.) that appear in both decor mods
    // and worldgen/biome mods. Only counted as decor when the tab is not already showing worldgen signals.
    private static final Set<String> STRUCTURAL_DECOR_STEMS = Set.of(
            "tile", "tiles", "brick", "bricks", "pillar", "column", "fence",
            "gate", "door", "trapdoor", "stairs", "slab", "wall", "sign"
    );

    private static final Set<String> FOOD_ITEM_STEMS = Set.of(
            "wine", "beer", "cider", "juice", "tea", "coffee", "cake", "pie", "bread", "soup", "stew",
            "salad", "sandwich", "pizza", "burger", "pasta", "sushi", "cheese", "grape", "grapes",
            "berry", "berries", "apple", "cherry", "tomato", "onion", "cabbage", "rice", "noodle",
            "dough", "jam", "feast", "meal", "drink", "brew", "vineyard", "ferment", "skillet", "kettle",
            "chocolate", "candy", "cookie", "muffin", "donut", "pancake", "waffle", "tart", "pudding",
            "syrup", "butter", "yogurt", "sausage", "bacon", "jerky", "curry", "ramen", "dumpling",
            "liquor", "cocktail", "whiskey", "vodka", "sake", "mead", "rum", "ale"
    );

    private static final Set<String> NON_STORAGE_QUALIFIERS = Set.of(
            "sleeping", "sleep", "bed", "hammock", "camp", "camping",
            "wine", "grape", "grapes", "apple", "juice", "cider", "beer", "brew", "ferment", "aging",
            "cheese", "tea", "coffee", "spice", "flower", "plant",
            "gift", "present", "music", "sound", "jukebox", "mail", "post", "letter", "boom"
    );

    private static final Set<String> TECH_ITEM_STEMS = Set.of(
            "gear", "cog", "cogwheel", "motor", "engine", "battery", "cell", "cable", "wire", "pipe",
            "conduit", "circuit", "chip", "processor", "generator", "solar", "turbine", "reactor",
            "machine", "compressor", "crusher", "smelter", "furnace", "pump", "valve", "boiler",
            "laser", "drone", "robot", "wrench", "alloy", "plate", "shaft", "belt", "capacitor",
            "transformer", "dynamo", "inverter", "sensor", "relay", "switch", "antenna", "drill",
            "quarry", "miner", "assembler", "extruder", "centrifuge", "electrolyzer", "refinery"
    );

    private static final Set<String> MAGIC_ITEM_STEMS = Set.of(
            "wand", "staff", "spell", "rune", "runes", "scroll", "grimoire", "tome", "mana", "arcane",
            "mystic", "ritual", "altar", "amulet", "talisman", "charm", "relic", "elixir", "potion",
            "essence", "ethereal", "astral", "eldritch", "sigil", "catalyst", "orb", "focus", "chalice",
            "cauldron", "enchant", "enchanted", "sorcery", "witch", "alchemy", "alchemical", "occult",
            "crystal", "gem", "soul", "spirit", "hex", "glyph", "spellbook", "broom", "incense"
    );

    private static final Set<String> STORAGE_ITEM_STEMS = Set.of(
            "chest", "barrel", "crate", "drawer", "drawers", "backpack", "bag", "pouch", "satchel",
            "shulker", "vault", "locker", "sack", "basket", "hopper", "storage", "bin", "silo",
            "tank", "canister", "box", "case", "trunk", "safe", "rack", "cabinet", "shelf", "bundle"
    );

    private static final Set<String> TRANSPORT_ITEM_STEMS = Set.of(
            "minecart", "cart", "boat", "ship", "raft", "rail", "rails", "track", "tracks", "train",
            "locomotive", "car", "truck", "plane", "aircraft", "airship", "balloon", "glider",
            "elytra", "jetpack", "saddle", "wagon", "carriage", "wheel", "tire", "sail", "propeller",
            "helm", "rudder", "waystone", "teleporter", "portal", "helicopter", "biplane", "submarine",
            "hovercraft", "bicycle", "motorcycle", "sled", "kayak", "canoe", "ferry", "signal",
            "wing", "wings", "automobile", "chassis", "asphalt", "road", "ramp", "bumper"
    );

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "that", "this", "from", "your", "into", "more", "adds", "add",
            "mod", "mods", "minecraft", "items", "item", "blocks", "block", "tab", "tabs", "new",
            "various", "different", "custom", "vanilla", "fabric", "forge", "neoforge", "version",
            "api", "lib", "library", "core", "common", "client", "server", "all", "are", "can", "you"
    );

    private static final Map<ModrinthCategory, Map<String, Double>> FEATURE_WEIGHTS = new EnumMap<>(ModrinthCategory.class);
    private static final Map<ModrinthCategory, Double> CLASS_TOTALS = new EnumMap<>(ModrinthCategory.class);
    private static final Map<ModrinthCategory, Double> CLASS_PRIORS = new EnumMap<>(ModrinthCategory.class);
    private static final Set<String> VOCABULARY = new HashSet<>();
    private static final double AVG_CLASS_TOTAL;

    static {
        initModel();
        double sum = 0.0;
        for (double total : CLASS_TOTALS.values()) {
            sum += total;
        }
        AVG_CLASS_TOTAL = CLASS_TOTALS.isEmpty() ? 1.0 : sum / CLASS_TOTALS.size();
    }

    private NaiveBayesTabClassifier() {
    }

    public static Optional<ModrinthCategory> classify(CreativeModeTab tab, ResourceLocation tabId,
                                                      ModFileLocator.ModMeta meta,
                                                      ModrinthTagResolver.ModrinthProjectTags modrinthTags) {
        Map<ModrinthCategory, Double> gains = scoreAll(tab, tabId, meta, modrinthTags);
        return pickBestFromScores(gains);
    }

    public static Optional<ModrinthCategory> pickBestFromScores(Map<ModrinthCategory, Double> gains) {
        if (gains.isEmpty()) {
            return Optional.empty();
        }
        ModrinthCategory best = null;
        double bestGain = Double.NEGATIVE_INFINITY;
        for (Map.Entry<ModrinthCategory, Double> entry : gains.entrySet()) {
            if (entry.getValue() > bestGain) {
                bestGain = entry.getValue();
                best = entry.getKey();
            }
        }
        if (best == null || bestGain < MIN_LOG_GAIN) {
            return Optional.empty();
        }
        return Optional.of(best);
    }

    public static Map<ModrinthCategory, Double> scoreAll(CreativeModeTab tab, ResourceLocation tabId,
                                                         ModFileLocator.ModMeta meta,
                                                         ModrinthTagResolver.ModrinthProjectTags modrinthTags) {
        Map<String, Double> features = extractFeatures(tab, tabId, meta, modrinthTags);
        if (features.isEmpty()) {
            return Map.of();
        }

        double vocabSize = Math.max(1.0, VOCABULARY.size());
        double nullDenominator = AVG_CLASS_TOTAL + LAPLACE_ALPHA * vocabSize;
        double nullScore = Math.log(1.0 / ModrinthCategory.values().length);
        for (double weight : features.values()) {
            nullScore += weight * Math.log(LAPLACE_ALPHA / nullDenominator);
        }

        Map<ModrinthCategory, Double> gains = new EnumMap<>(ModrinthCategory.class);
        for (ModrinthCategory category : ModrinthCategory.values()) {
            Map<String, Double> classMap = FEATURE_WEIGHTS.get(category);
            if (classMap == null) {
                continue;
            }
            double total = CLASS_TOTALS.getOrDefault(category, 0.0);
            double denom = total + LAPLACE_ALPHA * vocabSize;
            double logProb = Math.log(CLASS_PRIORS.getOrDefault(category, 0.04));

            for (Map.Entry<String, Double> entry : features.entrySet()) {
                double count = classMap.getOrDefault(entry.getKey(), 0.0);
                logProb += entry.getValue() * Math.log((count + LAPLACE_ALPHA) / denom);
            }
            gains.put(category, logProb - nullScore);
        }
        return gains;
    }

    private static Map<String, Double> extractFeatures(CreativeModeTab tab, ResourceLocation tabId,
                                                       ModFileLocator.ModMeta meta,
                                                       ModrinthTagResolver.ModrinthProjectTags modrinthTags) {
        Map<String, Double> features = new HashMap<>();

        // 1. Tab name & tab path tokens (strongest per-tab signal)
        addTokens(features, tabId.getPath(), 2.2);
        addTokens(features, tab.getDisplayName().getString(), 2.4);

        // 2. Mod ID, display name, and description tokens from loader metadata
        addTokens(features, tabId.getNamespace(), 1.6);
        addTokens(features, meta.displayName(), 1.6);
        addTokens(features, meta.description(), 0.9);

        // 3. Modrinth primary & additional tags (when available)
        for (String tag : modrinthTags.primary()) {
            String lower = tag.toLowerCase(Locale.ROOT);
            addFeature(features, "mr_primary:" + lower, 2.2);
        }
        for (String tag : modrinthTags.additional()) {
            String lower = tag.toLowerCase(Locale.ROOT);
            addFeature(features, "mr_extra:" + lower, 1.0);
        }

        // 4. Inspect actual items inside the tab (fast bounded sample)
        Collection<ItemStack> displayItems = tab.getDisplayItems();
        if (!displayItems.isEmpty()) {
            int sampled = 0;
            int foodCount = 0;
            int spawnEggCount = 0;
            int equipCount = 0;
            int blockCount = 0;
            int worldgenCount = 0;
            int decorCount = 0;
            int structuralDecorCount = 0;
            int techCount = 0;
            int magicCount = 0;
            int storageCount = 0;
            int transportCount = 0;
            Map<String, Integer> stemFreq = new HashMap<>();

            for (ItemStack stack : displayItems) {
                if (stack.isEmpty()) {
                    continue;
                }
                sampled++;
                boolean edible = RegistryCompat.isEdible(stack);
                boolean block = RegistryCompat.isBlockItem(stack);
                if (RegistryCompat.isSpawnEgg(stack)) {
                    spawnEggCount++;
                }
                if (RegistryCompat.isEquipment(stack)) {
                    equipCount++;
                }
                if (block) {
                    blockCount++;
                }

                ResourceLocation itemId = RegistryCompat.getItemId(stack.getItem());
                List<String> itemTokens = tokenize(itemId.getPath());
                boolean matchedWorldgen = false;
                boolean matchedDecor = false;
                boolean matchedStructuralDecor = false;
                boolean matchedFoodStem = false;
                boolean matchedTech = false;
                boolean matchedMagic = false;
                boolean matchedStorage = false;
                boolean matchedNonStorageQualifier = false;
                boolean matchedTransport = false;

                for (String tok : itemTokens) {
                    String norm = normalizeToVocab(tok);
                    stemFreq.merge(norm, 1, Integer::sum);
                    if (block && (WORLDGEN_ITEM_STEMS.contains(tok) || WORLDGEN_ITEM_STEMS.contains(norm))) {
                        matchedWorldgen = true;
                    }
                    if (block && (DECOR_ITEM_STEMS.contains(tok) || DECOR_ITEM_STEMS.contains(norm))) {
                        matchedDecor = true;
                    }
                    if (block && (STRUCTURAL_DECOR_STEMS.contains(tok) || STRUCTURAL_DECOR_STEMS.contains(norm))) {
                        matchedStructuralDecor = true;
                    }
                    if (FOOD_ITEM_STEMS.contains(tok) || FOOD_ITEM_STEMS.contains(norm)) {
                        matchedFoodStem = true;
                    }
                    if (TECH_ITEM_STEMS.contains(tok) || TECH_ITEM_STEMS.contains(norm)) {
                        matchedTech = true;
                    }
                    if (MAGIC_ITEM_STEMS.contains(tok) || MAGIC_ITEM_STEMS.contains(norm)) {
                        matchedMagic = true;
                    }
                    if (STORAGE_ITEM_STEMS.contains(tok) || STORAGE_ITEM_STEMS.contains(norm)) {
                        matchedStorage = true;
                    }
                    if (NON_STORAGE_QUALIFIERS.contains(tok) || NON_STORAGE_QUALIFIERS.contains(norm)) {
                        matchedNonStorageQualifier = true;
                    }
                    if (TRANSPORT_ITEM_STEMS.contains(tok) || TRANSPORT_ITEM_STEMS.contains(norm)) {
                        matchedTransport = true;
                    }
                }
                if (edible || matchedFoodStem) {
                    foodCount++;
                }
                if (matchedWorldgen) {
                    worldgenCount++;
                }
                if (matchedDecor) {
                    decorCount++;
                }
                if (matchedStructuralDecor && !matchedDecor) {
                    structuralDecorCount++;
                }
                if (matchedTech) {
                    techCount++;
                }
                if (matchedMagic) {
                    magicCount++;
                }
                if (matchedStorage && !matchedNonStorageQualifier) {
                    storageCount++;
                }
                if (matchedTransport) {
                    transportCount++;
                }
                if (sampled >= MAX_SAMPLED_ITEMS) {
                    break;
                }
            }

            if (sampled > 0) {
                double inv = 1.0 / sampled;
                double foodRatio = foodCount * inv;
                double spawnEggRatio = spawnEggCount * inv;
                double equipRatio = equipCount * inv;
                double blockRatio = blockCount * inv;
                double worldgenRatio = worldgenCount * inv;
                double pureDecorRatio = decorCount * inv;
                // Only include generic structural variants (stairs/slabs/bricks/walls) in decor
                // when the tab does not already show worldgen/biome signals.
                double effectiveDecorRatio = (decorCount + (worldgenRatio < 0.12 ? structuralDecorCount : 0)) * inv;
                double techRatio = techCount * inv;
                double magicRatio = magicCount * inv;
                double storageRatio = storageCount * inv;
                double transportRatio = transportCount * inv;

                if (worldgenRatio >= 0.28) {
                    addFeature(features, SIG_WORLDGEN_HIGH, 3.0);
                } else if (worldgenRatio >= 0.14) {
                    addFeature(features, SIG_WORLDGEN_MED, 1.8);
                }

                if (blockRatio >= 0.65 && foodRatio < 0.20) {
                    addFeature(features, SIG_MOSTLY_BLOCKS, 1.6);
                }

                // Only emit food signals when food is genuinely a primary part of the tab,
                // preventing biome/generation mods with 1-2 berries from being pulled into Food.
                if (foodRatio >= 0.40 && worldgenRatio < 0.25) {
                    addFeature(features, SIG_FOOD_DOMINANT, 3.4);
                } else if (foodRatio >= 0.20 && worldgenRatio < 0.20) {
                    addFeature(features, SIG_FOOD_MED, 2.0);
                }

                if (spawnEggRatio >= 0.25) {
                    addFeature(features, SIG_MOBS_HIGH, 3.2);
                } else if (spawnEggRatio >= 0.10) {
                    addFeature(features, SIG_MOBS_MED, 1.6);
                }

                if (equipRatio >= 0.35) {
                    addFeature(features, SIG_EQUIP_HIGH, 2.8);
                } else if (equipRatio >= 0.16) {
                    addFeature(features, SIG_EQUIP_MED, 1.5);
                }

                // Require either real decorative items (pureDecorRatio >= 0.08) or very high
                // structural-block concentration (>= 0.45) to emit SIG_DECOR_HIGH, so content/cave
                // mods with routine brick/stair/wall sets don't get misclassified as Decoration.
                if ((pureDecorRatio >= 0.08 && effectiveDecorRatio >= 0.28 || effectiveDecorRatio >= 0.45)
                        && worldgenRatio < 0.28) {
                    addFeature(features, SIG_DECOR_HIGH, 2.8);
                } else if (effectiveDecorRatio >= 0.14 && worldgenRatio < 0.22) {
                    addFeature(features, SIG_DECOR_MED, 1.5);
                }

                if (techRatio >= 0.18) {
                    addFeature(features, SIG_TECH_HIGH, 2.4);
                }
                if (magicRatio >= 0.18) {
                    addFeature(features, SIG_MAGIC_HIGH, 2.4);
                }
                if (storageRatio >= 0.18) {
                    addFeature(features, SIG_STORAGE_HIGH, 2.4);
                }
                if (transportRatio >= 0.18) {
                    addFeature(features, SIG_TRANSPORT_HIGH, 2.4);
                }

                // Add sublinearly weighted vocabulary tokens from item paths (only tokens in model vocabulary)
                for (Map.Entry<String, Integer> stem : stemFreq.entrySet()) {
                    if (VOCABULARY.contains(stem.getKey())) {
                        double sublinear = Math.min(1.6, 0.35 * Math.log(1.0 + stem.getValue()));
                        addFeature(features, stem.getKey(), sublinear);
                    }
                }
            }
        }

        // Keep only features present in vocabulary so unknown words don't dilute log-odds
        features.keySet().retainAll(VOCABULARY);
        return features;
    }

    private static void addTokens(Map<String, Double> features, String text, double weight) {
        if (text == null || text.isEmpty()) {
            return;
        }
        for (String tok : tokenize(text)) {
            addFeature(features, normalizeToVocab(tok), weight);
        }
    }

    private static String normalizeToVocab(String token) {
        if (VOCABULARY.contains(token) || token.length() <= 3) {
            return token;
        }
        if (token.endsWith("ies") && token.length() > 4) {
            String base = token.substring(0, token.length() - 3) + "y";
            if (VOCABULARY.contains(base)) {
                return base;
            }
        }
        if (token.endsWith("es") && token.length() > 4) {
            String base = token.substring(0, token.length() - 2);
            if (VOCABULARY.contains(base)) {
                return base;
            }
        }
        if (token.endsWith("s") && !token.endsWith("ss")) {
            String base = token.substring(0, token.length() - 1);
            if (VOCABULARY.contains(base)) {
                return base;
            }
        }
        if (token.endsWith("ing") && token.length() > 5) {
            String base = token.substring(0, token.length() - 3);
            if (VOCABULARY.contains(base)) {
                return base;
            }
            if (VOCABULARY.contains(base + "e")) {
                return base + "e";
            }
        }
        return token;
    }

    private static void addFeature(Map<String, Double> features, String key, double weight) {
        features.merge(key, weight, Double::sum);
    }

    private static List<String> tokenize(String raw) {
        List<String> out = new ArrayList<>();
        int len = raw.length();
        int start = -1;
        for (int i = 0; i < len; i++) {
            char character = raw.charAt(i);
            boolean isLetterOrDigit = Character.isLetterOrDigit(character);
            if (!isLetterOrDigit) {
                if (start >= 0) {
                    emitToken(raw, start, i, out);
                    start = -1;
                }
            } else {
                // Split camelCase boundaries (e.g., "NetherExoticism" -> "nether", "exoticism")
                if (start >= 0 && Character.isUpperCase(character) && i > start && Character.isLowerCase(raw.charAt(i - 1))) {
                    emitToken(raw, start, i, out);
                    start = i;
                } else if (start < 0) {
                    start = i;
                }
            }
        }
        if (start >= 0) {
            emitToken(raw, start, len, out);
        }
        return out;
    }

    private static void emitToken(String raw, int start, int end, List<String> out) {
        if (end - start < 2) {
            return;
        }
        String tok = raw.substring(start, end).toLowerCase(Locale.ROOT);
        if (!STOP_WORDS.contains(tok)) {
            out.add(tok);
        }
    }

    private static void initModel() {
        for (ModrinthCategory cat : ModrinthCategory.values()) {
            FEATURE_WEIGHTS.put(cat, new HashMap<>());
            CLASS_PRIORS.put(cat, 0.05);
            // Every category strongly responds to its own Modrinth primary & additional tag
            train(cat, 22.0, "mr_primary:" + cat.slug());
            train(cat, 10.0, "mr_extra:" + cat.slug());
        }

        // WORLDGEN (high prior + strong generation / biome / dimension / nature signals)
        CLASS_PRIORS.put(ModrinthCategory.WORLDGEN, 0.11);
        train(ModrinthCategory.WORLDGEN, 30.0, "mr_primary:worldgen", SIG_WORLDGEN_HIGH);
        train(ModrinthCategory.WORLDGEN, 16.0, "mr_extra:worldgen", SIG_WORLDGEN_MED, SIG_MOSTLY_BLOCKS);
        train(ModrinthCategory.WORLDGEN, 12.0,
                "worldgen", "biome", "biomes", "generation", "terrain", "dimension", "dimensions",
                "overworld", "nether", "end", "cave", "caves", "depths", "underground", "wilderness",
                "nature", "natural", "flora", "foliage", "ecosystem", "regions", "unexplored",
                "exoticism", "expansion", "nomansland", "darkerdepths", "biolith", "terralith",
                "plenty", "atmospheric", "autumnity", "environmental", "forest", "jungle", "desert",
                "swamp", "tundra", "mountain", "mountains", "canyon", "valley", "island", "ocean",
                "aquatic", "volcanic", "mesa", "savanna", "taiga", "grove", "meadow", "glade");
        train(ModrinthCategory.WORLDGEN, 7.0,
                "tree", "trees", "wood", "woods", "log", "logs", "leaves", "sapling", "saplings",
                "flower", "flowers", "plant", "plants", "mushroom", "mushrooms", "fungus", "moss",
                "vine", "vines", "stone", "rock", "rocks", "ore", "ores", "soil", "grass", "sand",
                "coral", "kelp", "basalt", "slate", "limestone", "marble", "geode", "ruins",
                "structure", "structures", "landscape", "land", "lands");

        // TECHNOLOGY
        CLASS_PRIORS.put(ModrinthCategory.TECHNOLOGY, 0.10);
        train(ModrinthCategory.TECHNOLOGY, 24.0, SIG_TECH_HIGH);
        train(ModrinthCategory.TECHNOLOGY, 12.0,
                "tech", "technology", "industrial", "industry", "machine", "machines", "machinery",
                "automation", "automate", "energy", "power", "electricity", "electric", "redstone",
                "kinetic", "kinetics", "mechanical", "mechanics", "engineering", "factory", "reactor",
                "nuclear", "solar", "turbine", "generator", "generators", "battery", "cable", "cables",
                "pipe", "pipes", "conduit", "conduits", "circuit", "computer", "computerized", "digital",
                "robot", "robotics", "drone", "laser", "quarry", "processor", "foundry", "smelter",
                "crusher", "compressor", "refinery", "pneumatic", "steam", "boiler", "gear", "gears",
                "cog", "cogwheel", "motor", "engine", "alloy", "wire", "wires", "wrench", "wireless",
                "furnace", "smelting", "processing", "mining");

        // MAGIC
        CLASS_PRIORS.put(ModrinthCategory.MAGIC, 0.09);
        train(ModrinthCategory.MAGIC, 24.0, SIG_MAGIC_HIGH);
        train(ModrinthCategory.MAGIC, 12.0,
                "magic", "magical", "arcane", "spell", "spells", "spellbook", "spellbooks", "wizard",
                "wizardry", "witch", "witchcraft", "sorcery", "mana", "ritual", "rituals", "altar",
                "rune", "runes", "runic", "alchemy", "alchemical", "potion", "potions", "elixir",
                "enchant", "enchanting", "enchantment", "enchantments", "wand", "wands", "staff",
                "staves", "grimoire", "tome", "scroll", "scrolls", "mystic", "mystical", "occult",
                "astral", "eldritch", "ethereal", "thaumaturgy", "blood", "soul", "souls", "spirit",
                "spirits", "totem", "amulet", "talisman", "charm", "relic", "relics", "hex", "glyph",
                "crystal", "crystals", "essence", "cauldron", "summon", "necromancy", "druid");

        // DECORATION
        CLASS_PRIORS.put(ModrinthCategory.DECORATION, 0.10);
        train(ModrinthCategory.DECORATION, 24.0, SIG_DECOR_HIGH);
        train(ModrinthCategory.DECORATION, 13.0, SIG_DECOR_MED, SIG_MOSTLY_BLOCKS);
        train(ModrinthCategory.DECORATION, 12.0,
                "decor", "deco", "decoration", "decorations", "decorative", "furniture", "furnishings",
                "building", "builder", "builders", "architecture", "architectural", "aesthetic",
                "cosmetic", "ornament", "ornamental", "chair", "chairs", "table", "tables", "sofa",
                "couch", "lamp", "lamps", "lantern", "lanterns", "chandelier", "candle", "candles",
                "curtain", "carpet", "rug", "vase", "plush", "plushie", "plushies", "statue", "banner",
                "painting", "paintings", "window", "windows", "shutter", "roof", "roofs", "tile",
                "tiles", "brick", "bricks", "pillar", "railing", "fence", "fences", "door", "doors",
                "trapdoor", "stairs", "slab", "wall", "sign", "signs", "clock", "bed", "desk", "bench",
                "hammock", "sleeping", "cushion", "pillow", "figurine", "trophy",
                "town", "townscape", "city", "urban", "street", "modern", "interior", "exterior", "props",
                "palette", "blockbox", "handy", "everycomp", "chipped", "framed", "glass");

        // FOOD
        CLASS_PRIORS.put(ModrinthCategory.FOOD, 0.08);
        train(ModrinthCategory.FOOD, 28.0, SIG_FOOD_DOMINANT);
        train(ModrinthCategory.FOOD, 14.0, SIG_FOOD_MED);
        train(ModrinthCategory.FOOD, 12.0,
                "food", "foods", "cooking", "cook", "culinary", "kitchen", "cuisine", "meal", "meals",
                "feast", "recipe", "recipes", "drink", "drinks", "beverage", "brew", "brewing", "tea",
                "coffee", "wine", "beer", "bakery", "baking", "cake", "pie", "bread", "soup", "stew",
                "salad", "sandwich", "pizza", "burger", "pasta", "sushi", "dessert", "candy", "sweet",
                "sweets", "confectionery", "chocolate", "delight", "delights", "farming", "farm",
                "crop", "crops", "harvest", "fruit", "fruits", "vegetable", "vegetables", "berry",
                "meat", "cheese", "spice", "spices", "croptopia", "pam", "edible", "eat",
                "hunger", "nutrition", "dining", "grill", "skillet", "pot", "chef",
                "vineyard", "winery", "brewery", "juice", "cider", "grape", "dish", "ingredient",
                "liquor", "alcohol", "cocktail", "whiskey", "vodka", "sake", "mead", "rum", "ale", "cookery");

        // EQUIPMENT
        CLASS_PRIORS.put(ModrinthCategory.EQUIPMENT, 0.08);
        train(ModrinthCategory.EQUIPMENT, 24.0, SIG_EQUIP_HIGH);
        train(ModrinthCategory.EQUIPMENT, 13.0, SIG_EQUIP_MED);
        train(ModrinthCategory.EQUIPMENT, 12.0,
                "equipment", "weapon", "weapons", "weaponry", "combat", "armor", "armour", "armory",
                "tool", "tools", "sword", "swords", "axe", "pickaxe", "shovel", "hoe", "bow", "bows",
                "crossbow", "arrow", "arrows", "shield", "shields", "spear", "halberd", "dagger",
                "katana", "hammer", "mace", "gun", "guns", "rifle", "pistol", "firearm", "ammo",
                "helmet", "chestplate", "leggings", "boots", "gauntlet", "trinket", "trinkets",
                "curio", "curios", "bauble", "baubles", "ring", "necklace", "cape", "cloak", "gear",
                "smithing", "forging", "melee", "ranged", "battle", "knight", "warrior");

        // MOBS
        CLASS_PRIORS.put(ModrinthCategory.MOBS, 0.07);
        train(ModrinthCategory.MOBS, 26.0, SIG_MOBS_HIGH);
        train(ModrinthCategory.MOBS, 14.0, SIG_MOBS_MED);
        train(ModrinthCategory.MOBS, 12.0,
                "mob", "mobs", "creature", "creatures", "animal", "animals", "wildlife", "fauna",
                "critter", "critters", "monster", "monsters", "beast", "beasts", "boss", "bosses",
                "dragon", "dragons", "dinosaur", "dinosaurs", "pet", "pets", "companion", "companions",
                "villager", "villagers", "npc", "npcs", "golem", "golems", "spawn", "egg", "eggs",
                "tame", "breeding", "mount", "mounts", "bird", "birds", "fish", "insect", "bugs",
                "maid", "entity", "ally", "follower", "hostile", "passive", "creeper",
                "alexsmobs", "mowzie", "cataclysm", "mutant", "undead", "zombie", "skeleton", "goblin");

        // STORAGE
        CLASS_PRIORS.put(ModrinthCategory.STORAGE, 0.07);
        train(ModrinthCategory.STORAGE, 24.0, SIG_STORAGE_HIGH);
        train(ModrinthCategory.STORAGE, 12.0,
                "storage", "store", "backpack", "backpacks", "bag", "bags", "pouch", "pouches",
                "satchel", "chest", "chests", "barrel", "barrels", "crate", "crates", "drawer",
                "drawers", "shulker", "vault", "locker", "sack", "inventory", "container", "containers",
                "logistics", "sorting", "sophisticated", "ironchest", "functionalstorage", "toms",
                "warehouse", "stockpile", "bin", "silo", "bundle", "bundles", "tank", "tanks");

        // TRANSPORTATION
        CLASS_PRIORS.put(ModrinthCategory.TRANSPORTATION, 0.07);
        train(ModrinthCategory.TRANSPORTATION, 24.0, SIG_TRANSPORT_HIGH);
        train(ModrinthCategory.TRANSPORTATION, 12.0,
                "transport", "transportation", "vehicle", "vehicles", "train", "trains", "railway",
                "railways", "rail", "rails", "track", "tracks", "minecart", "minecarts", "boat",
                "boats", "ship", "ships", "airship", "airships", "plane", "planes", "aircraft",
                "helicopter", "car", "cars", "truck", "motorcycle", "wagon", "carriage", "glider",
                "elytra", "jetpack", "balloon", "travel", "teleport", "teleporter", "waystone",
                "waystones", "portal", "portals", "elevator", "elevators", "escalator", "flight",
                "flying", "wing", "wings", "automobile", "asphalt", "mount", "saddle", "bridge", "road", "roads", "highway", "traffic");

        // ADVENTURE
        CLASS_PRIORS.put(ModrinthCategory.ADVENTURE, 0.06);
        train(ModrinthCategory.ADVENTURE, 11.0,
                "adventure", "dungeon", "dungeons", "quest", "quests", "explore", "exploration",
                "loot", "treasure", "artifact", "artifacts", "rpg", "roguelike", "tower", "fortress",
                "castle", "temple", "shrine", "expedition", "voyage", "bounty", "hunter", "map",
                "maps", "atlas", "compass", "wayfarer", "camp", "camping", "tent", "ruin", "ruins",
                "twilight", "aether", "bumblezone", "cataclysm", "bosses", "lootr");

        // ECONOMY
        CLASS_PRIORS.put(ModrinthCategory.ECONOMY, 0.04);
        train(ModrinthCategory.ECONOMY, 12.0,
                "economy", "currency", "coin", "coins", "money", "shop", "shops", "store", "market",
                "trade", "trading", "trader", "merchant", "bank", "banking", "wallet", "cash",
                "vending", "auction", "emerald", "gold", "price", "sell", "buy", "atm", "ticket");

        // GAME_MECHANICS
        CLASS_PRIORS.put(ModrinthCategory.GAME_MECHANICS, 0.04);
        train(ModrinthCategory.GAME_MECHANICS, 10.0,
                "mechanics", "mechanic", "gameplay", "survival", "hardcore", "temperature", "thirst",
                "sanity", "seasons", "weather", "physics", "gravity", "skills", "leveling", "xp",
                "experience", "sleep", "fatigue", "stamina", "revive", "corpse", "grave", "gravestone",
                "death", "claim", "chunks", "waypoints");

        // MINIGAME
        CLASS_PRIORS.put(ModrinthCategory.MINIGAME, 0.03);
        train(ModrinthCategory.MINIGAME, 12.0,
                "minigame", "minigames", "game", "games", "chess", "cards", "dice", "boardgame",
                "casino", "arcade", "soccer", "football", "basketball", "tennis", "golf", "racing",
                "pvp", "arena", "parkour", "paintball", "lasertag", "plush", "toy", "toys", "music",
                "instrument", "instruments", "disc", "record", "etched");

        // SOCIAL
        CLASS_PRIORS.put(ModrinthCategory.SOCIAL, 0.03);
        train(ModrinthCategory.SOCIAL, 12.0,
                "social", "multiplayer", "chat", "voice", "voicechat", "mail", "letter", "letters",
                "party", "guild", "team", "teams", "friends", "emote", "emotes", "emoji", "camera",
                "photo", "photograph", "exposure", "album", "radio", "speaker", "microphone", "walkie");

        // MANAGEMENT
        CLASS_PRIORS.put(ModrinthCategory.MANAGEMENT, 0.03);
        train(ModrinthCategory.MANAGEMENT, 12.0,
                "management", "admin", "operator", "moderation", "permissions", "ranks", "protect",
                "protection", "claim", "claims", "worldedit", "axiom", "wand", "debug", "profiling",
                "monitor", "backup", "command", "commands", "config", "scripting");

        // UTILITY
        CLASS_PRIORS.put(ModrinthCategory.UTILITY, 0.04);
        train(ModrinthCategory.UTILITY, 10.0,
                "utility", "utilities", "useful", "convenience", "qol", "quality", "torch", "torchmaster",
                "magnet", "trash", "trashcan", "repair", "anvil", "crafting", "workbench",
                "measuring", "tape", "ruler", "light", "lighting", "lantern", "flashlight", "spyglass",
                "zoom", "clock", "calendar", "clipboard", "book", "guide", "patchouli", "lexicon");

        // CURSED
        CLASS_PRIORS.put(ModrinthCategory.CURSED, 0.02);
        train(ModrinthCategory.CURSED, 12.0,
                "cursed", "meme", "memes", "silly", "joke", "funny", "chaos", "chaotic", "random",
                "weird", "bizarre", "goofy", "april", "fools", "shitpost", "brainrot", "troll");

        // Compute totals per class
        for (Map.Entry<ModrinthCategory, Map<String, Double>> entry : FEATURE_WEIGHTS.entrySet()) {
            double total = 0.0;
            for (double v : entry.getValue().values()) {
                total += v;
            }
            CLASS_TOTALS.put(entry.getKey(), total);
        }
    }

    private static void train(ModrinthCategory category, double weight, String... features) {
        Map<String, Double> map = FEATURE_WEIGHTS.get(category);
        for (String feature : features) {
            String key = feature.toLowerCase(Locale.ROOT);
            map.merge(key, weight, Double::sum);
            VOCABULARY.add(key);
        }
    }
}
