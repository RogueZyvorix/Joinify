import me.modmuss50.mpp.ReleaseType

plugins {
    id("dev.architectury.loom") version "1.13-SNAPSHOT"
    id("me.modmuss50.mod-publish-plugin")
}

val loader = sc.current.project.substringAfterLast("-")
val isFabric = loader == "fabric"
val isForge = loader == "forge"
val isNeoForge = loader == "neoforge"

version = "${sc.properties["mod.version"]}+${sc.current.version}-${loader}"
base.archivesName = sc.properties["mod.id"]

val requiredJava: JavaVersion = when {
    sc.current.parsed >= "1.20.6" -> JavaVersion.VERSION_21
    sc.current.parsed >= "1.18" -> JavaVersion.VERSION_17
    sc.current.parsed >= "1.17" -> JavaVersion.VERSION_16
    else -> JavaVersion.VERSION_1_8
}

val compatibleVersions: List<String> = sc.properties.rawOrNull("mod", "mc_releases")
    ?.asList().orEmpty().map { it.toString() }

loom {
    silentMojangMappingsLicense()

    if (isFabric) {
        @Suppress("UnstableApiUsage")
        accessWidenerPath = sc.process(
            rootProject.file("src/main/resources/joinify.ct"),
            "build/processed.ct"
        )
    }

    runConfigs.all {
        ideConfigGenerated(true)
        runDir = "../../run"
    }
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://maven.architectury.dev/")
    maven("https://maven.minecraftforge.net/")
    maven("https://maven.neoforged.net/releases/")
}

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    mappings(loom.officialMojangMappings())

    if (isFabric) {
        modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
        fun fapi(vararg modules: String) {
            for (it in modules) modImplementation(fabricApi.module(it, sc.properties["deps.fabric_api"]))
        }
        fapi(
            "fabric-lifecycle-events-v1",
            "fabric-key-binding-api-v1",
            "fabric-screen-api-v1",
            "fabric-rendering-v1",
            "fabric-networking-api-v1"
        )
    }

    if (isForge) {
        "forge"("net.minecraftforge:forge:${sc.properties["deps.forge"]}")
    }

    if (isNeoForge) {
        "neoForge"("net.neoforged:neoforge:${sc.properties["deps.neoforge"]}")
    }
}

java {
    withSourcesJar()
    targetCompatibility = requiredJava
    sourceCompatibility = requiredJava
    toolchain {
        languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
    }
}

tasks {
    withType<Jar>().configureEach {
        manifest.attributes["MixinConfigs"] = "joinify.mixins.json"
    }

    withType<ProcessResources>().configureEach {
        val mixinJava = "JAVA_${requiredJava.majorVersion}"
        filesMatching("*.mixins.json") { expand("java" to mixinJava) }
    }

    processResources {
        fun MutableMap<String, String>.register(key: String, property: String) {
            val value: String = sc.properties[property]
            inputs.property(key, value)
            set(key, value)
        }

        val loaderVersionValue = if (isFabric) sc.properties["deps.fabric_loader"] else "0"
        val packFormatValue = sc.properties["mod.pack_format"]
        val props = buildMap {
            register("id", "mod.id")
            register("name", "mod.name")
            register("version", "mod.version")
            register("minecraft", "mod.mc_compat")
            inputs.property("loader_version", loaderVersionValue)
            set("loader_version", loaderVersionValue)
            inputs.property("pack_format", packFormatValue)
            set("pack_format", packFormatValue)
        }

        filesMatching("fabric.mod.json") { expand(props) }
        filesMatching("META-INF/mods.toml") { expand(props) }
        filesMatching("META-INF/neoforge.mods.toml") { expand(props) }
        filesMatching("pack.mcmeta") { expand(props) }

        if (isFabric) {
            exclude("META-INF/mods.toml", "META-INF/neoforge.mods.toml")
        } else if (isForge) {
            exclude("fabric.mod.json", "META-INF/neoforge.mods.toml")
        } else if (isNeoForge) {
            exclude("fabric.mod.json", "META-INF/mods.toml")
        }
    }


    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds mod jars and copies results to `build/libs/{mod version}/`"
        dependsOn("remapJar", "remapSourcesJar")
        inputs.property("version", sc.properties["mod.version"])
        from(named("remapJar"))
        from(named("remapSourcesJar"))
        into(rootProject.layout.buildDirectory.file("libs/${sc.properties["mod.version"]}"))
    }
}


// publishMods block omitted in phase 1 build; see stonecutter.gradle.kts for publish task wiring.
