package net.to0pa.tab_assembler.client.data;

import org.jspecify.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.ModOrigin;
//?} elif neoforge {
/*import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;
*///?} elif forge {
/*import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;
*///?}

public final class ModFileLocator {
    public record ModMeta(String modId, String displayName, String description, Set<String> requiredDeps) {
        public static ModMeta empty(String modId) {
            return new ModMeta(modId, modId, "", Collections.emptySet());
        }
    }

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

    public static ModMeta readModMeta(String modId) {
        if (modId == null || modId.isEmpty() || "minecraft".equals(modId)) {
            return ModMeta.empty(modId == null ? "" : modId);
        }
        try {
            //? if fabric {
            return FabricLoader.getInstance().getModContainer(modId)
                    .map(container -> {
                        ModMetadata meta = container.getMetadata();
                        String name = meta.getName() != null ? meta.getName() : modId;
                        String desc = meta.getDescription() != null ? meta.getDescription() : "";
                        Set<String> deps = new HashSet<>();
                        for (ModDependency dep : meta.getDependencies()) {
                            if (dep.getKind() == ModDependency.Kind.DEPENDS) {
                                deps.add(dep.getModId().toLowerCase(Locale.ROOT));
                            }
                        }
                        return new ModMeta(modId, name, desc, deps);
                    })
                    .orElseGet(() -> ModMeta.empty(modId));
            //?} elif neoforge {
            /*return ModList.get().getModContainerById(modId)
                    .map(container -> {
                        IModInfo info = container.getModInfo();
                        String name = info.getDisplayName() != null ? info.getDisplayName() : modId;
                        String desc = info.getDescription() != null ? info.getDescription() : "";
                        Set<String> deps = new HashSet<>();
                        for (IModInfo.ModVersion dep : info.getDependencies()) {
                            if (dep.getType() == IModInfo.DependencyType.REQUIRED) {
                                deps.add(dep.getModId().toLowerCase(Locale.ROOT));
                            }
                        }
                        return new ModMeta(modId, name, desc, deps);
                    })
                    .orElseGet(() -> ModMeta.empty(modId));
            *///?} elif forge {
            /*return ModList.get().getModContainerById(modId)
                    .map(container -> {
                        IModInfo info = container.getModInfo();
                        String name = info.getDisplayName() != null ? info.getDisplayName() : modId;
                        String desc = info.getDescription() != null ? info.getDescription() : "";
                        Set<String> deps = new HashSet<>();
                        for (IModInfo.ModVersion dep : info.getDependencies()) {
                            if (dep.isMandatory()) {
                                deps.add(dep.getModId().toLowerCase(Locale.ROOT));
                            }
                        }
                        return new ModMeta(modId, name, desc, deps);
                    })
                    .orElseGet(() -> ModMeta.empty(modId));
            *///?}
        } catch (Exception ignored) {
            return ModMeta.empty(modId);
        }
    }

    public static String modVersion(String modId) {
        try {
            //? if fabric {
            return FabricLoader.getInstance().getModContainer(modId)
                    .map(container -> container.getMetadata().getVersion().getFriendlyString())
                    .orElse("0.1.0");
            //?} else {
            /*return ModList.get().getModContainerById(modId)
                    .map(container -> container.getModInfo().getVersion().toString())
                    .orElse("0.1.0");
            *///?}
        } catch (Exception ignored) {
            return "0.1.0";
        }
    }
}
