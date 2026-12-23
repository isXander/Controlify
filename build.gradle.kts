@file:Suppress("UnstableApiUsage")

import net.fabricmc.loom.task.RemapJarTask
import net.fabricmc.loom.task.prod.ClientProductionRunTask
import java.time.Duration

plugins {
    id("controlify-common")

    alias(libs.plugins.fabric.loom) apply false
    alias(libs.plugins.neoforged.gradle.userdev) apply false
    alias(libs.plugins.modstitch.multiloader)
    alias(libs.plugins.modstitch.manifests)
    alias(libs.plugins.mod.publish.plugin)
}

val modVersion = providers.gradleProperty("mod.version").get() + providers.gradleProperty("mod.version-suffix").get()
val minecraftVersion = property("dep.minecraft")!!.toString()
version = "$modVersion+mc$minecraftVersion"

base.archivesName = "controlify"

java.toolchain.languageVersion = JavaLanguageVersion.of(21)

// Fabric mods are in intermediary, so everything that depends on one goes through a `mod*` configuration
val fabricModDependency = configurations.dependencyScope("fabricModDependency")
configurations.named("modFabricCompileOnly") { extendsFrom(fabricModDependency) }
configurations.named("modFabricLocalRuntime") { extendsFrom(fabricModDependency) }

val neoforgeModDependency = configurations.dependencyScope("neoforgeModDependency")
configurations.neoforgeCompileOnly { extendsFrom(neoforgeModDependency) }
configurations.neoforgeLocalRuntime { extendsFrom(neoforgeModDependency) }

// 1.21.1: common mixins must compile against NeoForge's older Mixin, whose annotations differ from Fabric Loader's
configurations.compileClasspath {
	resolutionStrategy.force("net.fabricmc:sponge-mixin:0.16.4+mixin.0.8.7")
}

val fabricApiBom = dependencies.platform("net.fabricmc.fabric-api:fabric-api-bom:${property("dep.fapi")}")

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    mappings(loom.officialMojangMappings())
    fabricLoader(libs.fabric.loader)

	ifPresent("dep.neoforge") {
		neoforgeImplementation("net.neoforged:neoforge:${property("dep.neoforge")}")
	}

    modCompileOnly(fabricApiBom)
	"modFabricImplementation"(fabricApiBom)
	"modFabricImplementation"("net.fabricmc.fabric-api:fabric-resource-loader-v0")
	"modFabricImplementation"("net.fabricmc.fabric-api:fabric-networking-api-v1")
	"modFabricImplementation"("net.fabricmc.fabric-api:fabric-command-api-v2")
	"modFabricImplementation"("net.fabricmc.fabric-api:fabric-lifecycle-events-v1")
	"modFabricImplementation"("net.fabricmc.fabric-api:fabric-entity-events-v1")
	"modFabricImplementation"("net.fabricmc.fabric-api:fabric-screen-api-v1")
	"modFabricImplementation"("net.fabricmc.fabric-api:fabric-rendering-v1")
	"modFabricImplementation"("net.fabricmc.fabric-api:fabric-item-group-api-v1")
	"modFabricImplementation"("net.fabricmc.fabric-api:fabric-key-binding-api-v1")
	"modFabricImplementation"("net.fabricmc.fabric-api:fabric-tag-api-v1")
	"modFabricImplementation"("net.fabricmc.fabric-api:fabric-convention-tags-v2")
	// this needs to be on main because fabric is shared with main jar
	modCompileOnly("net.fabricmc.fabric-api:fabric-transitive-access-wideners-v1")
    "modFabricLocalRuntime"("net.fabricmc.fabric-api:fabric-api:${property("dep.fapi")}")

    commonApi(libs.sdl.java.api)
    commonInclude(libs.sdl.java.api)
    commonApi(libs.sdl.java.backend.jna)
    commonInclude(libs.sdl.java.backend.jna)

	commonApi(libs.steamworks.api)
	commonInclude(libs.steamworks.api)
	commonApi(libs.steamworks.jna)
	commonInclude(libs.steamworks.jna)

    commonApi(libs.quilt.parsers.json)

    // later Minecraft versions ship it
    commonCompileOnly(libs.jspecify)

    modCompileOnlyApi("dev.isxander:yet-another-config-lib:${property("dep.yacl")}") {
		exclude(group = "net.fabricmc.fabric-api")
	}
    "modFabricApi"("dev.isxander:yet-another-config-lib:${property("dep.yacl")}")
	ifPresent("dep.yacl-neoforge") {
		neoforgeApi("dev.isxander:yet-another-config-lib:$it")
	}

	ifPresent("dep.mod-menu") {
		"modFabricCompileOnly"("maven.modrinth:modmenu:$it")
	}

    ifPresent("dep.sodium") {
        modCompileOnly("net.caffeinemc:sodium-fabric:$it") {
			exclude(group = "net.fabricmc.fabric-api")
		}
        fabricModDependency("net.caffeinemc:sodium-fabric:$it")
        // 1.21.1: its POM lists Forgified Fabric API modules, which the jar already embeds
        neoforgeModDependency("net.caffeinemc:sodium-neoforge:$it") {
			exclude(group = "org.sinytra.forgified-fabric-api")
		}
		neoforgeModDependency("net.caffeinemc:sodium-neoforge-mod:$it")
    }

    ifPresent("dep.iris") {
        modCompileOnly("maven.modrinth:iris:$it")
		"modFabricCompileOnly"("maven.modrinth:iris:$it")
    }
    ifPresent("dep.iris-neoforge") {
        neoforgeCompileOnly("maven.modrinth:iris:$it")
    }

    ifPresent("dep.svc") {
        modCompileOnly("maven.modrinth:simple-voice-chat:$it")
        "modFabricCompileOnly"("maven.modrinth:simple-voice-chat:$it")
    }
    ifPresent("dep.svc-neoforge") {
        neoforgeCompileOnly("maven.modrinth:simple-voice-chat:$it")
    }

    ifPresent("dep.fancy-menu") {
        modCompileOnly("maven.modrinth:fancymenu:$it")
        "modFabricCompileOnly"("maven.modrinth:fancymenu:$it")
    }
    ifPresent("dep.fancy-menu-neoforge") {
        neoforgeCompileOnly("maven.modrinth:fancymenu:$it")
    }
}

/// Stonecutter

stonecutter {
    constants {
        put("iris", hasProperty("dep.iris"))
        put("mod_menu", hasProperty("dep.mod-menu"))
        put("sodium", hasProperty("dep.sodium"))
        put("simple_voice_chat", hasProperty("dep.svc"))
        put("fancy_menu", hasProperty("dep.fancy-menu"))
    }
}

/// Metadata file generation

val minecraftRange = property("meta.minecraft-range")!!.toString()
val supportedMinecraftVersions = manifests.minecraftReleasesMatching(minecraftRange)

val commonManifest = manifests.manifest {
    modId = providers.gradleProperty("mod.id")
    version = project.version.toString()
    displayName = providers.gradleProperty("mod.name")
    description = providers.gradleProperty("mod.description")
    authors.add("isXander")
    iconPath = "icon.png"
    licenses.add("LGPL-3.0-or-later")
    issueTrackerUrl = providers.gradleProperty("mod.issuesUrl")
    sourcesUrl = providers.gradleProperty("mod.sourcesUrl")
    homepage = sourcesUrl

    mixin("controlify.mixins.json")
    mixin("controlify-compat.yacl.mixins.json")
    ifPresent("dep.iris") { mixin("controlify-compat.iris.mixins.json") }
    ifPresent("dep.sodium") { mixin("controlify-compat.sodium.mixins.json") }
    ifPresent("dep.svc") { mixin("controlify-compat.simple-voice-chat.mixins.json") }
    mixin("controlify-compat.rrls.mixins.json")

    dependency("minecraft", REQUIRED, minecraftRange)
    dependency("yet_another_config_lib_v3", REQUIRED, property("meta.yacl-range")!!.toString())
}
manifests {
    val rrlsData = mapOf<String, Any>("rrls" to mapOf(
        // must match the getReloadId() of every ControlifyReloadListener
        "force_load" to listOf(
            "controlify:default_config",
            "controlify:controller_type",
            "controlify:default_binds",
            "controlify:contextual/domain/in_game",
            "controlify:contextual/domain/container",
            "controlify:contextual/ruleset/guide",
            "controlify:contextual/ruleset/trigger_effect",
            "controlify:contextual/ruleset/feedback",
            "controlify:activators",
            "controlify:controller_mapping",
            "controlify:feedback_groups",
            "controlify:feedback_effects",
            "controlify:radial_icons",
            "controlify:font_mappings",
            "controlify:keyboard_layout",
        )
    ))

    fabricModJson(sourceSets.fabric.get()) {
        from(commonManifest)

        entrypoint("modmenu", "dev.isxander.controlify.fabric.compat.ModMenuIntegration")
        entrypoint("main", "dev.isxander.controlify.fabric.impl.ControlifyBootstrap")
        entrypoint("client", "dev.isxander.controlify.fabric.impl.ControlifyBootstrap")
        entrypoint("server", "dev.isxander.controlify.fabric.impl.ControlifyBootstrap")
        dependency("fabricloader", REQUIRED, "[0.19,)")

        mixin("controlify-platform.fabric.mixins.json")

        customData.putAll(rrlsData)
    }

    ifPresent("dep.neoforge") {
        neoForgeModsToml(sourceSets.neoforge.get()) {
            from(commonManifest)

            // both are mandatory on 1.21.1's FML 4
            modLoader = "javafml"
            loaderVersion = "[4,)"

            mixin("controlify-platform.neoforge.mixins.json")

            modProperties.putAll(rrlsData)
        }
    }
}

tasks.withType<Jar>().configureEach {
    from(rootProject.file("LICENSE")) {
        into("META-INF")
    }
}

// the neoforge main compile check reveals javac inconsistencies with
// incremental compilation and anonymous class constructor parameter LVT
tasks.withType<JavaCompile>().configureEach {
	options.compilerArgs.add("-parameters")
}

/// Natives in the jar

//val includeNatives = sc.current.parsed < "26.3"
val includeNatives = true

stonecutter.constants.put("natives_in_jar", includeNatives)

if (includeNatives) {
    data class NativeTarget(
        val classifier: String,
        val ext: String,
        val jarDir: String,
        val fileName: String,
        val configurationName: String,
    )

    val nativeTargets = listOf(
        NativeTarget(classifier = "linux-aarch64", ext = "so", jarDir = "linux-aarch64/", fileName = "libSDL3", configurationName = "offlineNativeLinuxAarch64"),
        NativeTarget(classifier = "linux-x86_64", ext = "so", jarDir = "linux-x86-64/", fileName = "libSDL3", configurationName = "offlineNativeLinuxX86_64"),
        NativeTarget(classifier = "macos-aarch64", ext = "dylib", jarDir = "darwin-aarch64/", fileName = "libSDL3", configurationName = "offlineNativeMacAarch64"),
        NativeTarget(classifier = "macos-x86_64", ext = "dylib", jarDir = "darwin-x86-64/", fileName = "libSDL3", configurationName = "offlineNativeMacX86_64"),
        NativeTarget(classifier = "windows-x86_64", ext = "dll", jarDir = "win32-x86-64/", fileName = "SDL3", configurationName = "offlineNativeWinX86_64"),
        NativeTarget(classifier = "windows-aarch64", ext = "dll", jarDir = "win32-aarch64/", fileName = "SDL3", configurationName = "offlineNativeWinAarch64"),
    )

    val nativeConfigurations = nativeTargets.associate { target ->
        target.configurationName to configurations.create(target.configurationName)
    }

    nativeTargets.forEach { target ->
        dependencies {
            val sdlVersion = libs.versions.sdl.natives.get()
            val configuration = nativeConfigurations[target.configurationName]!!
            configuration("dev.isxander.sdl:sdl-natives:${sdlVersion}:${target.classifier}@${target.ext}")
            configuration("dev.isxander.sdl:sdl-natives:${sdlVersion}:${target.classifier}@${target.ext}.md5")
        }
    }

    val prepareNatives = tasks.register<Sync>("prepareNativeResources") {
        group = "controlify/internal"

        into(layout.buildDirectory.dir("generated-resources/sdl-natives"))

        nativeTargets.forEach { target ->
            from(configurations.named(target.configurationName)) {
                into(target.jarDir)
                rename { fileName ->
                    "${target.fileName}.${target.ext}${if (fileName.endsWith(".md5")) ".md5" else ""}"
                }
            }
        }
    }

    sourceSets {
        main {
            resources.srcDir(prepareNatives.map { it.destinationDir })
        }
    }

    tasks.processResources {
        dependsOn(prepareNatives)
    }
}

/// Screen names

// `<intermediary>=<mojang>` for every vanilla screen, so ScreenClassNames can save names that main can read
val generateScreenNames = tasks.register<Sync>("generateScreenNames") {
	group = "controlify/internal"

	// tiny v2: `c <official> <intermediary> <named>`, separated by tabs
	from(provider { loom.mappingsFile })
	into(layout.buildDirectory.dir("generated-resources/screen-names"))
	rename { "controlify-screen-names.properties" }
	val screenClass = Regex("""c\t[^\t]+\t([^\t]+)\t([^\t]+Screen(?:\$[^\t]+)?)""")
	filter { line ->
		screenClass.matchEntire(line)?.destructured?.let { (intermediary, mojang) ->
			"$intermediary=$mojang".replace('/', '.')
		}
	}
}

sourceSets.main {
	resources.srcDir(generateScreenNames.map { it.destinationDir })
}

/// Testing

// Fabric's client gametest API does not exist for 1.21.1, so there is no gametest source set.
sourceSets.test {
	compileClasspath += sourceSets.fabric.get().output
	runtimeClasspath += sourceSets.fabric.get().output
}
configurations.named("testCompileClasspath") {
	extendsFrom(configurations.named("fabricCompileClasspath"))
}
configurations.named("testRuntimeClasspath") {
	extendsFrom(configurations.named("fabricRuntimeClasspath"))
}

dependencies {
	testImplementation(libs.fabric.loader.junit)
}

/// Launch test
///
/// A mod that plays through the real game and exits with 0 if nothing failed, in place of main's client gametests,
/// as Fabric's API for those doesn't exist for 1.21.1.
/// It is never part of the released jars. It uses no loader API, so one source set serves both loaders.

val launchtest = sourceSets.create("launchtest") {
	compileClasspath += sourceSets.main.get().output
	runtimeClasspath += sourceSets.fabric.get().output
}
configurations.named(launchtest.compileClasspathConfigurationName) {
	extendsFrom(configurations.compileClasspath.get())
}
configurations.named(launchtest.runtimeClasspathConfigurationName) {
	extendsFrom(configurations.named("fabricRuntimeClasspath").get())
}
tasks.check { dependsOn(launchtest.classesTaskName) }

// also fails for an optional injector that matches nothing
val strictMixins = "mixin.debug.countInjections"

val launchtestJar = tasks.register<Jar>("launchtestJar") {
	from(launchtest.output)
	archiveClassifier = "launchtest-neoforge"
	destinationDirectory = layout.buildDirectory.dir("devlibs")
}
val remapLaunchtestJar = tasks.register<RemapJarTask>("remapLaunchtestJar") {
	inputFile = launchtestJar.flatMap { it.archiveFile }
	classpath.setFrom(launchtest.compileClasspath)
	archiveClassifier = "launchtest-fabric"
	destinationDirectory = layout.buildDirectory.dir("devlibs")
}

dependencies {
	productionRuntimeMods("net.fabricmc.fabric-api:fabric-api:${property("dep.fapi")}")
	productionRuntimeMods("dev.isxander:yet-another-config-lib:${property("dep.yacl")}")
}

// runs the released jar, in intermediary
val prodFabricLaunchTest = tasks.register<ClientProductionRunTask>("prodFabricLaunchTest") {
	group = "verification"
	mods.setFrom(tasks.named("remapFabricJar"), remapLaunchtestJar, configurations.productionRuntimeMods)
	runDir = layout.buildDirectory.dir("launchtest/prodFabric")
	jvmArgs.add("-D$strictMixins=true")
}

/// Example addon
///
/// A Fabric mod that uses the public API the way the docs describe it.
/// Docs pages import its snippets by `// #region` markers, so the snippets always compile.

val example = sourceSets.create("example") {
	compileClasspath += sourceSets.fabric.get().output
	runtimeClasspath += sourceSets.fabric.get().output
}
configurations.named(example.compileClasspathConfigurationName) {
	extendsFrom(configurations.named("fabricCompileClasspath").get())
}
configurations.named(example.runtimeClasspathConfigurationName) {
	extendsFrom(configurations.named("fabricRuntimeClasspath").get())
}

tasks.test {
	useJUnitPlatform()

	val testRunDir = layout.buildDirectory.dir("junit-run")
	workingDir = testRunDir.get().asFile
	doFirst { testRunDir.get().asFile.mkdirs() }

	// ResourceFormatsTest decodes every shipped resource file, including the example addon's
	val resourceRoots = listOf("src/main/resources", "src/example/resources").map { rootProject.file(it) }
	inputs.files(resourceRoots).withPropertyName("resourceRoots")
	systemProperty("controlify.test.resourceRoots", resourceRoots.joinToString(File.pathSeparator) { it.absolutePath })
}

/// Run configs

// Fabric
loom.runConfigs {
	configureEach {
		runDirectory = layout.projectDirectory.dir("run")
	}

	register("exampleClient") {
		client()
		sourceSet = example.name
	}

	register("fabricLaunchTest") {
		client()
		sourceSet = launchtest.name
		property(strictMixins, "true")
		runDirectory = layout.buildDirectory.dir("launchtest/fabric")
	}
}

// NeoForge
runs {
	configureEach {
		workingDirectory = layout.projectDirectory.dir("run")

		// 1.21.1: FML ignores libraries on the classpath unless the run lists them
		dependencies {
			runtime(libs.sdl.java.api)
			runtime(libs.sdl.java.backend.jna)
			runtime(libs.steamworks.api)
			runtime(libs.steamworks.jna)
		}
	}

	ifPresent("dep.neoforge") {
		register("neoforgeClient") {
			runType("client")
		}
		register("neoforgeLaunchTest") {
			runType("client")
			systemProperty(strictMixins, "true")
			workingDirectory = layout.buildDirectory.dir("launchtest/neoforge")
		}
	}
}

// NeoGradle adds main's classpath, which is Loom's. FML warns about its Fabric jars on a screen that needs a click.
tasks.withType<JavaExec>().named { it.startsWith("runNeoforge") }.configureEach {
	val neoforgeClasspath = sourceSets.neoforge.get().runtimeClasspath + sourceSets.main.get().output
	// NeoGradle would replace it if set any earlier
	doFirst { (this as JavaExec).classpath = neoforgeClasspath }
}

// every launch test starts with a fresh game directory
listOf(
	"runFabricLaunchTest" to "fabric",
	"prodFabricLaunchTest" to "prodFabric",
).forEach { (taskName, directory) ->
	val gameDirectory = layout.buildDirectory.dir("launchtest/$directory")
	tasks.named { it == taskName }.configureEach {
		doFirst {
			gameDirectory.get().asFile.deleteRecursively()
			gameDirectory.get().asFile.mkdirs()
		}
		// the test has its own timeout, but only from when mixins load
		timeout = Duration.ofMinutes(10)
	}
}

val prepareNeoforgeLaunchTest = tasks.register<Sync>("prepareNeoforgeLaunchTest") {
	into(layout.buildDirectory.dir("launchtest/neoforge"))
	// a jar, because as a source set of the run it would bring its Fabric classpath with it
	from(launchtestJar) { into("mods") }
	// NeoForge's early window opens a dialog and waits for it if there is no monitor
	from(resources.text.fromString("earlyWindowControl = false\n")) {
		into("config")
		rename { "fml.toml" }
	}
}
tasks.named { it == "runNeoforgeLaunchTest" }.configureEach {
	dependsOn(prepareNeoforgeLaunchTest)
	timeout = Duration.ofMinutes(10)
}

/// Publishing

publishMods {
    from(rootProject.publishMods)
    dryRun = rootProject.publishMods.dryRun

	version = "$modVersion+mc$minecraftVersion"
	displayName = version.map { "Controlify $it" }

    // The loaders run on different mappings, so each has its own jar and its own upload
    fun publishLoader(loader: String, loaderName: String, jar: Provider<RegularFile>) {
        modrinth("modrinth$loaderName") {
            file = jar
            modLoaders.add(loader)
            version = "$modVersion+mc$minecraftVersion-$loader"
            displayName = "Controlify $modVersion+mc$minecraftVersion for $loaderName"

            accessToken = providers.environmentVariable("MODRINTH_TOKEN")
            projectId = providers.gradleProperty("modrinth.id")
            environment = CLIENT_ONLY_SERVER_OPTIONAL
            announcementTitle = "Modrinth ($loaderName $minecraftVersion)"
            minecraftVersions.addAll(supportedMinecraftVersions)

            requires("yacl")
            if (loader == "fabric") {
                requires("fabric-api")
                optional("modmenu")
            }
        }

        curseforge("curseforge$loaderName") {
            file = jar
            modLoaders.add(loader)
            version = "$modVersion+mc$minecraftVersion-$loader"
            displayName = "Controlify $modVersion+mc$minecraftVersion for $loaderName"

            accessToken = providers.environmentVariable("CURSEFORGE_TOKEN")
            projectId = providers.gradleProperty("curseforge.id")
            projectSlug = providers.gradleProperty("curseforge.slug")
            client = true
            server = true
            announcementTitle = "Curseforge ($loaderName $minecraftVersion)"
            minecraftVersions.addAll(supportedMinecraftVersions)

            requires("yacl")
            if (loader == "fabric") {
                requires("fabric-api")
                optional("modmenu")
            }
        }
    }

    publishLoader("fabric", "Fabric", tasks.named<AbstractArchiveTask>("remapFabricJar").flatMap { it.archiveFile })
    publishLoader("neoforge", "NeoForge", tasks.named<AbstractArchiveTask>("neoforgeJarJar").flatMap { it.archiveFile })
}

publishing {
    publications {
        register<MavenPublication>("mavenJava") {
			artifactId = "controlify"

            // includes the common, Fabric and NeoForge jars as variants
            from(components["java"])
        }
    }
}

/// Utilities

fun <T> ifPresent(property: String, block: (String) -> T): T? {
    return if (hasProperty(property)) {
        block(property(property).toString())
    } else {
        null
    }
}
