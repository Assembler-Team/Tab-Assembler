package net.to0pa.tab_assembler.client.data;

import org.jspecify.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;

//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModOrigin;
//?} elif neoforge {
/*import net.neoforged.fml.ModList;
*///?} elif forge {
/*import net.minecraftforge.fml.ModList;
*///?}

public final class ModFileLocator {
    private ModFileLocator() {
    }

    public static @Nullable Path findModJar(String modId) {
        if (modId == null || modId.isEmpty() || "minecraft".equals(modId)) {
            return null;
        }
        try {
            //? if fabric {
            return FabricLoader.getInstance().getModContainer(modId)
                    .map(container -> {
                        ModOrigin origin = container.getOrigin();
                        if (origin.getKind() == ModOrigin.Kind.PATH) {
                            for (Path path : origin.getPaths()) {
                                if (Files.isRegularFile(path)) {
                                    return path;
                                }
                            }
                        }
                        return null;
                    })
                    .orElse(null);
            //?} else {
            /*return ModList.get().getModContainerById(modId)
                    .map(container -> container.getModInfo().getOwningFile().getFile().getFilePath())
                    .filter(Files::isRegularFile)
                    .orElse(null);
            *///?}
        } catch (Exception ignored) {
            return null;
        }
    }
}
