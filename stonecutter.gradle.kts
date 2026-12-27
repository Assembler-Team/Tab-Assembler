import me.modmuss50.mpp.ReleaseType

plugins {
    id("net.neoforged.moddev") version "2.0.149" apply false
    id("net.neoforged.moddev.legacyforge") version "2.0.149" apply false
    id("me.modmuss50.mod-publish-plugin") version "2.2.1"
    id("com.macuguita.mod-assembler") version "0.1.0" apply false
    alias(ft.plugins.default) apply false
    alias(ft.plugins.fabric) apply false
    alias(ft.plugins.neoforge) apply false
    id("co.uzzu.dotenv.gradle") version "4.0.0"
}

stonecutter active "1.21.1-fabric"

stonecutter parameters {
    val (version, loader) = current.project.split('-', limit = 2)

    properties {
        tags(version, loader)
    }

    constants {
        match(loader, "fabric", "neoforge", "forge")
    }

    swaps["mod_version"] = "\"${properties["mod.version"]}\";"
    swaps["minecraft"] = "\"${current.version}\";"

    replacements {
        regex(current.parsed < "1.21") {
            replace(
                "ResourceLocation\\.fromNamespaceAndPath\\(", "new ResourceLocation(",
                "new ResourceLocation\\(", "ResourceLocation.fromNamespaceAndPath("
            )
        }

        regex(current.parsed >= "1.21.11") {
            replace("\\bResourceLocation\\b", "Identifier", "\\bIdentifier\\b", "ResourceLocation")
        }

        regex(current.parsed >= "26.1") {
            replace("\\bGuiGraphics\\b", "GuiGraphicsExtractor", "\\bGuiGraphicsExtractor\\b", "GuiGraphics")
            replace("\\brenderBackground\\(", "extractBackground(", "\\bextractBackground\\(", "renderBackground(")
        }
    }
}

publishMods {
    val token: String? = env.fetchOrNull("GITHUB_TOKEN")
    dryRun = token == null || sc.properties.getAs<Boolean>("publish.dry_run")

    type = ReleaseType.of(sc.properties["publish.status"])
    version = sc.properties["mod.version"]
    displayName = "${sc.properties["mod.name"]} ${sc.properties["mod.version"]}"
    changelog = providers.fileContents(layout.projectDirectory.file("CHANGELOG-latest.md")).asText

    github {
        accessToken = token
        repository = "Assembler-Team/Tab-Assembler"
        commitish = "main"
        tagName = "v${sc.properties["mod.version"]}"
        allowEmptyFiles = true
    }
}

stonecutter tasks {
    order("publishModrinth")
    order("publishCurseforge")
}

// ./gradlew buildAll -> builds every version and copies the jars to build/libs/<mod version>/
if (project == rootProject) {
    tasks.register("buildAll") {
        group = "tab assembler"
        description = "Builds the mod for every Minecraft version and loader."
        subprojects.forEach { dependsOn("${it.path}:buildAndCollect") }
    }
}
