import me.modmuss50.mpp.ReleaseType
import dev.kikugie.stonecutter.controller.task.StonecutterTaskMutexService

plugins {
    id("net.neoforged.moddev.legacyforge")
    id("me.modmuss50.mod-publish-plugin")
    `maven-publish`
    id("com.macuguita.mod-assembler")
    alias(ft.plugins.default)
}

version = "${sc.properties["mod.version"]}+${sc.current.version}"
base.archivesName = "${sc.properties["mod.id"]}-forge"

val requiredJava: JavaVersion = when {
    sc.current.parsed >= "1.18" -> JavaVersion.VERSION_17
    else -> JavaVersion.VERSION_16
}

val compatibleVersions: List<String> = sc.properties.rawOrNull("mod", "mc_releases")
    ?.asList().orEmpty().map { it.toString() }

dependencies {
    annotationProcessor("org.spongepowered:mixin:${sc.properties["deps.mixin"]}:processor")
    compileOnly(annotationProcessor("io.github.llamalad7:mixinextras-common:${sc.properties["deps.mixinextras"]}")!!)
    implementation("io.github.llamalad7:mixinextras-forge:${sc.properties["deps.mixinextras"]}")
    jarJar("io.github.llamalad7:mixinextras-forge:${sc.properties["deps.mixinextras"]}:slim")
    compileOnly("org.jspecify:jspecify:${sc.properties["deps.jspecify"]}")
}

sourceSets {
    main {
        java.srcDir("src/client/java")
        resources.srcDir("src/client/resources")
    }
}

legacyForge {
    enable {
        forgeVersion = sc.properties["deps.forge_loader"]
    }

    mods {
        register(sc.properties["mod.id"]) {
            sourceSet(sourceSets.main.get())
        }
    }

    runs {
        register("client") {
            gameDirectory = rootProject.file("run")
            client()
        }
    }
}

mixin {
    add(sourceSets.main.get(), "tab_assembler.refmap.json")
    config("tab_assembler.client.mixins.json")
}

modAssembler {
    modId = sc.properties["mod.id"]
    name = sc.properties["mod.name"]
    version = sc.properties["mod.version"]
    description = sc.properties["mod.description"]
    license(sc.properties["mod.license"])
    icon = "assets/tab_assembler/icon.png"
    author("To0pa", mapOf("homepage" to "https://to0pa.net/"))
    author("macuguita", mapOf("homepage" to "https://macuguita.com/"))

    forge {
        loaderVersion = sc.properties["mod.loader_range"]
        displayTest = "IGNORE_ALL_VERSION"
        depends("forge", sc.properties["mod.loader_range"]) { clientOnly() }
        depends("minecraft", sc.properties["mod.mc_compat"]) { clientOnly() }
        depends("assembler_core", "[1.0.1,)") { clientOnly() }
    }
}

fletchingTable {
    mixins.configure(sourceSets.main) {
        mixin("tab_assembler.client.mixins.json", "client") { env("CLIENT") }
    }

    lang.configure(sourceSets.main) {}
}

dependencies {
    modApi("com.macuguita:assembler_core-forge:${sc.properties["deps.assembler_core"]}")
    // LegacyForge's modApi remapping strips transitive non-mod dependencies from compileClasspath; assembler_core bundles these at runtime.
    compileOnly("com.macuguita:assembler-imgui-binding:1.90.0+assembler.1") { isTransitive = false }
    compileOnly("dev.yumi.commons:yumi-commons-core:1.0.0") { isTransitive = false }
    compileOnly("dev.yumi.commons:yumi-commons-event:1.0.0") { isTransitive = false }
}

java {
    withSourcesJar()
    targetCompatibility = requiredJava
    sourceCompatibility = requiredJava

    toolchain {
        vendor = JvmVendorSpec.ADOPTIUM
        languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
    }
}

tasks {
    processResources {
        fun MutableMap<String, String>.register(key: String, property: String) {
            val value: String = sc.properties[property]
            inputs.property(key, value)
            set(key, value)
        }

        val props = buildMap {
            register("name", "mod.name")
            register("pack_format", "mod.pack_format")
        }

        filesMatching("pack.mcmeta") { expand(props) }

        val mixinJava = "JAVA_${requiredJava.majorVersion}"
        inputs.property("java", mixinJava)
        filesMatching("*.mixins.json") {
            expand("java" to mixinJava)
            filter { if (it.trim() == "{") """{ "refmap": "tab_assembler.refmap.json",""" else it }
        }

        exclude("*.ct")
    }

    jar {
        val licenseName = "${sc.properties["mod.name"]}_LICENSE.md"
        from(rootProject.file("LICENSE.md")) { rename { licenseName } }
    }

    named("createMinecraftArtifacts") {
        dependsOn("stonecutterGenerate")
        usesService(StonecutterTaskMutexService.create(gradle, name))
    }

    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds mod jars and copies results to `build/libs/{mod version}/`"

        inputs.property("version", sc.properties["mod.version"])
        from(named<Jar>("reobfJar").flatMap { it.archiveFile }, named<Jar>("sourcesJar").flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${sc.properties["mod.version"]}"))
    }

    withType<AbstractPublishToMaven>().configureEach {
        usesService(StonecutterTaskMutexService.create(gradle, name))
    }
}

publishMods {
    val modrinthToken: String? = env.fetchOrNull("MODRINTH_TOKEN")
    val publishMr: Boolean = sc.properties.getAs("publish.modrinth")
    val curseforgeToken: String? = env.fetchOrNull("CURSEFORGE_TOKEN")
    val publishCf: Boolean = sc.properties.getAs("publish.curseforge")
    val releaseToken: String? = env.fetchOrNull("GITHUB_TOKEN")
    val publishRelease: Boolean = sc.properties.getAs("publish.github")

    dryRun = sc.properties.getAs<Boolean>("publish.dry_run")
        || (publishMr && modrinthToken == null)
        || (publishCf && curseforgeToken == null)
        || (publishRelease && releaseToken == null)
    type = ReleaseType.of(sc.properties["publish.status"])
    file = tasks.named<Jar>("reobfJar").flatMap { it.archiveFile }
    additionalFiles.from(tasks.named<Jar>("sourcesJar").flatMap { it.archiveFile })
    displayName = "${sc.properties["mod.name"]} Forge ${sc.properties["mod.version"]} for ${sc.current.version}"
    changelog = providers.fileContents(rootProject.layout.projectDirectory.file("CHANGELOG-latest.md")).asText
    modLoaders.add("forge")

    if (publishMr) modrinth {
        projectId = sc.properties["publish.modrinth_id"]
        accessToken = modrinthToken
        minecraftVersions.addAll(compatibleVersions)
    }

    if (publishCf) curseforge {
        projectId = sc.properties["publish.curseforge_id"]
        accessToken = curseforgeToken
        minecraftVersions.addAll(compatibleVersions)
        client = true
        server = false
    }

    if (publishRelease) github {
        accessToken = releaseToken
        parent(rootProject.tasks.named("publishGithub"))
    }
}

publishing {
    repositories {
        val mavenUsername: String? = env.fetchOrNull("MAVEN_USERNAME")
        val mavenPassword: String? = env.fetchOrNull("MAVEN_PASSWORD")
        if (sc.properties.getAs<Boolean>("publish.maven") && mavenUsername != null && mavenPassword != null) maven(sc.properties["publish.maven_url"]) {
            name = "Maven"
            credentials {
                username = mavenUsername
                password = mavenPassword
            }
        }
    }

    publications {
        register<MavenPublication>("maven") {
            groupId = sc.properties["mod.group"]
            artifactId = "${sc.properties["mod.id"]}-forge"
            from(components["java"])
        }
    }
}
