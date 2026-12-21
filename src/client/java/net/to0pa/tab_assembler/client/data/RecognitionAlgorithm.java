package net.to0pa.tab_assembler.client.data;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;

import java.util.Locale;

public enum RecognitionAlgorithm {
    NAIVE_BAYES("naive_bayes", "tab_assembler.settings.recognition.naive_bayes"),
    MODRINTH("modrinth", "tab_assembler.settings.recognition.modrinth");

    public static final Codec<RecognitionAlgorithm> CODEC = Codec.STRING.xmap(
            RecognitionAlgorithm::fromId,
            RecognitionAlgorithm::id
    );

    private final String id;
    private final String translationKey;

    RecognitionAlgorithm(String id, String translationKey) {
        this.id = id;
        this.translationKey = translationKey;
    }

    public String id() {
        return id;
    }

    public Component displayName() {
        return Component.translatable(translationKey);
    }

    public static RecognitionAlgorithm fromId(String raw) {
        if (raw == null) {
            return NAIVE_BAYES;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (RecognitionAlgorithm algo : values()) {
            if (algo.id.equals(normalized)) {
                return algo;
            }
        }
        return NAIVE_BAYES;
    }
}
