package net.to0pa.tab_assembler.client.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.to0pa.tab_assembler.TabAssembler;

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
                             boolean returnToGroupsOnOpen, boolean askToSortNewMods,
                             RecognitionAlgorithm recognitionAlgorithm) {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private record Settings(boolean animations, boolean soberTabs, boolean returnToGroupsOnOpen,
                            boolean askToSortNewMods, RecognitionAlgorithm recognitionAlgorithm) {
        static final MapCodec<Settings> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("animations")
                        .xmap(opt -> opt.orElse(true), Optional::of)
                        .forGetter(Settings::animations),
                Codec.BOOL.optionalFieldOf("sober_tabs")
                        .xmap(opt -> opt.orElse(false), Optional::of)
                        .forGetter(Settings::soberTabs),
                Codec.BOOL.optionalFieldOf("return_to_groups_on_open")
                        .xmap(opt -> opt.orElse(false), Optional::of)
                        .forGetter(Settings::returnToGroupsOnOpen),
                Codec.BOOL.optionalFieldOf("ask_to_sort_new_mods")
                        .xmap(opt -> opt.orElse(true), Optional::of)
                        .forGetter(Settings::askToSortNewMods),
                RecognitionAlgorithm.CODEC.optionalFieldOf("recognition_algorithm")
                        .xmap(opt -> opt.orElse(RecognitionAlgorithm.NAIVE_BAYES), Optional::of)
                        .forGetter(Settings::recognitionAlgorithm)
        ).apply(instance, Settings::new));
    }

    // Older DataFixerUpper versions write the keys of a group of more than 4 fields out of order,
    // so the settings are nested to keep the file readable
    public static final Codec<TabGroupConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Settings.MAP_CODEC.forGetter(TabGroupConfig::settings),
            TabGroup.CODEC.listOf().fieldOf("groups").forGetter(TabGroupConfig::groups),
            ResourceLocation.CODEC.listOf().optionalFieldOf("hidden_tabs")
                    .xmap(opt -> opt.orElse(List.of()), Optional::of)
                    .forGetter(TabGroupConfig::hiddenTabs),
            CustomTab.CODEC.listOf().optionalFieldOf("custom_tabs")
                    .xmap(opt -> opt.orElse(List.of()), Optional::of)
                    .forGetter(TabGroupConfig::customTabs)
    ).apply(instance, (settings, groups, hiddenTabs, customTabs) -> new TabGroupConfig(groups, hiddenTabs, customTabs,
            settings.animations(), settings.soberTabs(), settings.returnToGroupsOnOpen(),
            settings.askToSortNewMods(), settings.recognitionAlgorithm())));

    private Settings settings() {
        return new Settings(animations, soberTabs, returnToGroupsOnOpen, askToSortNewMods, recognitionAlgorithm);
    }

    public static Path configPath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("tab_assembler.json");
    }

    public static Optional<TabGroupConfig> load() {
        Path path = configPath();
        if (!Files.isRegularFile(path)) {
            return Optional.empty();
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement json = JsonParser.parseReader(reader);
            return CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> TabAssembler.LOGGER.warn("Failed to parse tab_assembler.json: {}", err));
        } catch (Exception e) {
            TabAssembler.LOGGER.error("Error reading {}", path, e);
            return Optional.empty();
        }
    }

    public static void save(TabGroupConfig config) {
        Path path = configPath();
        try {
            Files.createDirectories(path.getParent());
            Optional<JsonElement> encoded = CODEC.encodeStart(JsonOps.INSTANCE, config)
                    .resultOrPartial(err -> TabAssembler.LOGGER.warn("Failed to encode tab_assembler.json: {}", err));
            if (encoded.isEmpty()) {
                return;
            }
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(encoded.get(), writer);
                writer.write('\n');
            }
        } catch (IOException e) {
            TabAssembler.LOGGER.error("Error writing {}", path, e);
        }
    }
}
