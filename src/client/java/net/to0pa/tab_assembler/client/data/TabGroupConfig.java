package net.to0pa.tab_assembler.client.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.to0pa.tab_assembler.TabAssembler;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public record TabGroupConfig(List<TabGroup> groups, List<ResourceLocation> hiddenTabs,
                             List<CustomTab> customTabs, boolean animations, boolean soberTabs,
                             RecognitionAlgorithm recognitionAlgorithm) {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    public static final Codec<TabGroupConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            TabGroup.CODEC.listOf().fieldOf("groups").forGetter(TabGroupConfig::groups),
            ResourceLocation.CODEC.listOf().optionalFieldOf("hidden_tabs")
                    .xmap(opt -> opt.orElse(List.of()), Optional::of)
                    .forGetter(TabGroupConfig::hiddenTabs),
            CustomTab.CODEC.listOf().optionalFieldOf("custom_tabs")
                    .xmap(opt -> opt.orElse(List.of()), Optional::of)
                    .forGetter(TabGroupConfig::customTabs),
            Codec.BOOL.optionalFieldOf("animations").forGetter(cfg -> Optional.of(cfg.animations())),
            Codec.BOOL.optionalFieldOf("disable_animations").forGetter(cfg -> Optional.empty()),
            Codec.BOOL.optionalFieldOf("sober_tabs")
                    .xmap(opt -> opt.orElse(false), Optional::of)
                    .forGetter(TabGroupConfig::soberTabs),
            RecognitionAlgorithm.CODEC.optionalFieldOf("recognition_algorithm")
                    .xmap(opt -> opt.orElse(RecognitionAlgorithm.NAIVE_BAYES), Optional::of)
                    .forGetter(TabGroupConfig::recognitionAlgorithm)
    ).apply(instance, (groups, hiddenTabs, customTabs, animationsOpt, legacyDisableOpt, soberTabs, algo) -> {
        boolean animations = animationsOpt.orElseGet(() -> !legacyDisableOpt.orElse(false));
        return new TabGroupConfig(groups, hiddenTabs, customTabs, animations, soberTabs, algo);
    }));

    public static Path configPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("tab_assembler.json");
    }

    public static @Nullable TabGroupConfig load() {
        Path path = configPath();
        if (!Files.isRegularFile(path)) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement json = JsonParser.parseReader(reader);
            return CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> TabAssembler.LOGGER.warn("Failed to parse tab_assembler.json: {}", err))
                    .orElse(null);
        } catch (Exception e) {
            TabAssembler.LOGGER.error("Error reading {}", path, e);
            return null;
        }
    }

    public static void save(TabGroupConfig config) {
        Path path = configPath();
        try {
            Files.createDirectories(path.getParent());
            JsonElement encoded = CODEC.encodeStart(JsonOps.INSTANCE, config)
                    .resultOrPartial(err -> TabAssembler.LOGGER.warn("Failed to encode tab_assembler.json: {}", err))
                    .orElse(null);
            if (encoded == null) {
                return;
            }
            JsonElement formatted = orderKeysForReadability(encoded);
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(formatted, writer);
                writer.write('\n');
            }
        } catch (IOException e) {
            TabAssembler.LOGGER.error("Error writing {}", path, e);
        }
    }

    private static JsonElement orderKeysForReadability(JsonElement encoded) {
        if (!encoded.isJsonObject()) {
            return encoded;
        }
        JsonObject raw = encoded.getAsJsonObject();
        JsonObject root = new JsonObject();
        copyKey(raw, root, "animations");
        copyKey(raw, root, "sober_tabs");
        copyKey(raw, root, "recognition_algorithm");

        JsonArray orderedGroups = new JsonArray();
        JsonElement rawGroups = raw.get("groups");
        if (rawGroups != null && rawGroups.isJsonArray()) {
            for (JsonElement elem : rawGroups.getAsJsonArray()) {
                if (elem.isJsonObject()) {
                    JsonObject gRaw = elem.getAsJsonObject();
                    JsonObject gOrdered = new JsonObject();
                    copyKey(gRaw, gOrdered, "id");
                    copyKey(gRaw, gOrdered, "name");
                    copyKey(gRaw, gOrdered, "icon");
                    copyKey(gRaw, gOrdered, "color");
                    copyKey(gRaw, gOrdered, "tabs");
                    orderedGroups.add(gOrdered);
                } else {
                    orderedGroups.add(elem);
                }
            }
        }
        root.add("groups", orderedGroups);
        copyKey(raw, root, "hidden_tabs");

        JsonElement rawCustomTabs = raw.get("custom_tabs");
        if (rawCustomTabs != null && rawCustomTabs.isJsonArray()) {
            JsonArray orderedCustom = new JsonArray();
            for (JsonElement elem : rawCustomTabs.getAsJsonArray()) {
                if (elem.isJsonObject()) {
                    JsonObject cRaw = elem.getAsJsonObject();
                    JsonObject cOrdered = new JsonObject();
                    copyKey(cRaw, cOrdered, "id");
                    copyKey(cRaw, cOrdered, "name");
                    copyKey(cRaw, cOrdered, "icon");
                    copyKey(cRaw, cOrdered, "items");
                    orderedCustom.add(cOrdered);
                } else {
                    orderedCustom.add(elem);
                }
            }
            root.add("custom_tabs", orderedCustom);
        }
        return root;
    }

    private static void copyKey(JsonObject from, JsonObject to, String key) {
        if (from.has(key)) {
            to.add(key, from.get(key));
        }
    }
}
