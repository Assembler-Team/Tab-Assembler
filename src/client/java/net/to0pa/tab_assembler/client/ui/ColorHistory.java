package net.to0pa.tab_assembler.client.ui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.to0pa.tab_assembler.TabAssembler;
import net.to0pa.tab_assembler.client.data.TabGroup;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ColorHistory {
    public static final int SIZE = 10;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Codec<List<Integer>> CODEC = TabGroup.HEX_COLOR_CODEC.listOf();
    private static final List<Integer> COLORS = new ArrayList<>();
    private static volatile boolean loaded;

    private ColorHistory() {
    }

    public static List<Integer> colors() {
        load();
        return COLORS;
    }

    public static void add(int color) {
        load();
        Integer rgb = color & 0xFFFFFF;
        COLORS.remove(rgb);
        COLORS.add(0, rgb);
        while (COLORS.size() > SIZE) {
            COLORS.remove(COLORS.size() - 1);
        }
        save();
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("config")
                .resolve("tab_assembler_color_history.json");
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path path = file();
        if (!Files.isRegularFile(path)) {
            return;
        }
        try {
            CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(path)))
                    .resultOrPartial(TabAssembler.LOGGER::warn)
                    .ifPresent(list -> {
                        int count = Math.min(SIZE, list.size());
                        for (int i = 0; i < count; i++) {
                            COLORS.add(list.get(i) & 0xFFFFFF);
                        }
                    });
        } catch (IOException | RuntimeException e) {
            TabAssembler.LOGGER.warn("Could not read color history", e);
        }
    }

    private static void save() {
        CODEC.encodeStart(JsonOps.INSTANCE, COLORS)
                .resultOrPartial(TabAssembler.LOGGER::warn)
                .ifPresent(json -> {
                    try {
                        Path path = file();
                        Files.createDirectories(path.getParent());
                        Files.writeString(path, GSON.toJson(json) + "\n");
                    } catch (IOException e) {
                        TabAssembler.LOGGER.warn("Could not save color history", e);
                    }
                });
    }
}
