import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.io.FilterReader
import java.io.Reader
import java.io.StringReader
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.Properties

plugins {
    java
    eclipse
    `maven-publish`
    // Their versions are in stonecutter.gradle.kts.
    id("net.neoforged.moddev")
    id("me.modmuss50.mod-publish-plugin")
}

// This script is run once for each Minecraft, in versions/<minecraft>/. Paths and properties are the ones of that folder;
// rootProject has what every version shares.
val minecraftVersion = property("minecraft_version").toString()
val before26 = stonecutter.current.parsed < "26"

/** Whether this Minecraft has the mod: its versions/<minecraft>/gradle.properties names a version of it. */
fun has(mod: String) = hasProperty("${mod}_version")

// -Plowest runs the game with the versions of lowest-versions.properties. Chapters is still compiled against those of
// gradle.properties, like the jar that players get. Only NeoForge has one version for both.
val lowestVersions = Properties().apply { file("lowest-versions.properties").inputStream().use { load(it) } }

/**
 * The version of a mod or of NeoForge in the runs. `-Pneo=<version>` is for the mods that need a newer NeoForge
 * than Chapters does.
 */
fun runVersion(name: String) =
    (if (hasProperty("lowest")) lowestVersions.getProperty(name) else null) ?: property(name).toString()

group = property("mod_group_id")!!
version = "${property("mod_version")}+mc$minecraftVersion"

base {
    archivesName.set(property("mod_id").toString())
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(property("java_version").toString()))
}

repositories {
    mavenCentral()
    maven("https://maven.neoforged.net/releases")
    maven("https://maven.latvian.dev/releases") {
        content {
            includeGroup("dev.latvian.mods")
            includeGroup("dev.latvian.apps")
        }
    }
    maven("https://maven.blamejared.com") {
        content {
            includeGroup("mezz.jei")
            includeGroup("net.mezzdev.config")
        }
    }
    maven("https://maven.terraformersmc.com/releases") {
        content {
            includeGroup("dev.emi")
        }
    }
    maven("https://modmaven.dev/") {
        content {
            includeGroup("mekanism")
        }
    }
    maven("https://maven.createmod.net") {
        content {
            includeGroup("com.simibubi.create")
            includeGroup("net.createmod.ponder")
        }
    }
    maven("https://maven.theillusivec4.top/") {
        content {
            includeGroup("top.theillusivec4.curios")
        }
    }
    // Accessories, and what it needs: owo and one module of the Forgified Fabric API.
    maven("https://maven.wispforest.io/releases") {
        content {
            includeGroupAndSubgroups("io.wispforest")
        }
    }
    maven("https://maven.su5ed.dev/releases") {
        content {
            includeGroupAndSubgroups("org.sinytra")
        }
    }
    maven("https://api.modrinth.com/maven") {
        content {
            includeGroup("maven.modrinth")
        }
    }
    // REI, and Cloth Config which it needs to run.
    maven("https://maven.shedaniel.me/") {
        content {
            includeGroupAndSubgroups("me.shedaniel")
        }
    }
    maven("https://maven.architectury.dev/") {
        content {
            includeGroup("dev.architectury")
        }
    }
    maven("https://maven.ftb.dev/releases") {
        content {
            includeGroup("dev.ftb.mods")
        }
    }
}

// Architectury and REI mark their classes with an annotation of Fabric, which no jar here has. The compiler warns about
// each of them, and no option turns that off. Never part of a jar or of a run.
val stubsSourceSet = sourceSets.create("stubs")
dependencies {
    compileOnly(stubsSourceSet.output)
}

// Every warning of the compiler stops the build of the mod itself. The harness and the tests are free.
tasks.named<JavaCompile>("compileJava") {
    // classfile: annotations that the jars of other mods carry without their classes. processing: Mixin has no processor here.
    // cast: what 1.21 has to cast has the type already in 26. The build of 1.21 still tells of a cast that nobody needs.
    val lint = "-Xlint:all,-classfile,-processing" + if (before26) "" else ",-cast"
    options.compilerArgs.addAll(listOf(lint, "-Xmaxwarns", "500", "-Werror"))
}

// Dev-only GameTests and the client harness. Not part of the published jar (jar uses source set main).
val e2eSourceSet = sourceSets.create("e2e") {
    compileClasspath += sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().runtimeClasspath
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}

// MachineSpeed, by which the time limits of the unit benchmark and of the game benchmarks follow the machine.
listOf(sourceSets.test.get(), e2eSourceSet).forEach { it.java.srcDir(rootProject.file("src/speed/java")) }

// Minecraft 26 has no annotation for GameTests any more. These are the same ones, and what registers their tests.
fun SourceSet.annotatedGameTests() {
    if (!before26) {
        java.srcDir(rootProject.file("src/gametests26/java"))
    }
}
e2eSourceSet.annotatedGameTests()

/** An item in a recipe file. */
fun ingredient(id: String) = if (before26) "{ \"item\": \"$id\" }" else "\"$id\""

// The recipes of the tests are written as 1.21 reads them.
if (!before26) {
    tasks.withType<ProcessResources>().configureEach {
        filesMatching("data/*/recipe/*.json") {
            filter { line -> line.replace(Regex("\\{ \"item\": (\"[^\"]+\") }"), "$1") }
        }
    }
}

// Big datapack used only by the perf runs. Kept out of the normal GameTest and client runs.
val generateE2ePerfPack = tasks.register("generateE2ePerfPack") {
    val out = layout.buildDirectory.dir("generated/e2e-perf")
    outputs.dir(out)
    doLast {
        val root = out.get().asFile
        val items = 2000
        val recipes = 5000
        val bulk = 1500
        fun write(path: String, text: String) {
            val file = root.resolve(path)
            file.parentFile.mkdirs()
            file.writeText(text)
        }
        val tag = StringBuilder()
        tag.append("{\n  \"values\": [\n")
        for (i in 0 until bulk) {
            tag.append("    \"chapters_e2e:perf_").append(i).append("\"")
            if (i < bulk - 1) tag.append(",")
            tag.append("\n")
        }
        tag.append("  ]\n}\n")
        write("data/chapters_e2e/tags/item/perf_bulk.json", tag.toString())
        val stageItems = StringBuilder()
        stageItems.append("{\n  \"items\": [\n    \"#chapters_e2e:perf_bulk\"\n  ]\n}\n")
        write("data/chapters/chapters/stages/e2e_perf_bulk.json", stageItems.toString())
        for (s in 0 until 40) {
            val body = StringBuilder()
            body.append("{\n  \"items\": [\n")
            for (i in 0 until 50) {
                val id = (s * 50 + i) % items
                body.append("    \"chapters_e2e:perf_").append(id).append("\"")
                if (i < 49) body.append(",")
                body.append("\n")
            }
            body.append("  ]\n}\n")
            write("data/chapters/chapters/stages/e2e_perf_$s.json", body.toString())
        }
        // Namespace entries: each one expands over the whole item registry when the indices are rebuilt.
        for (s in 0 until 20) {
            write("data/chapters/chapters/stages/e2e_perf_ns_$s.json", "{\n  \"items\": [\n    \"@chapters_e2e\"\n  ]\n}\n")
        }
        // Every entity of the game, and items that leave the loot.
        write(
            "data/chapters/chapters/stages/e2e_perf_world.json",
            "{ \"entities\": [\"@minecraft\"], \"restrictions\": { \"preventLoot\": true }, \"items\": [\"#chapters_e2e:perf_bulk\"] }\n"
        )
        for (r in 0 until recipes) {
            val input = r % items
            val output = (r + 1) % items
            write(
                "data/chapters_e2e/recipe/perf_$r.json",
                """
                {
                  "type": "minecraft:crafting_shapeless",
                  "ingredients": [${ingredient("chapters_e2e:perf_$input")}],
                  "result": { "id": "chapters_e2e:perf_$output", "count": 1 }
                }
                """.trimIndent() + "\n"
            )
        }
    }
}

val e2ePerfSourceSet = sourceSets.create("e2eperf") {
    resources.srcDir(layout.buildDirectory.dir("generated/e2e-perf"))
}
tasks.named("processE2eperfResources") { dependsOn(generateE2ePerfPack) }

// The pack of the large client runs, which time JEI and EMI: every item and fluid is locked, and 20 000 recipes make them.
// A crafting recipe tells its result, while a viewer has to build the layout of a smithing recipe to know it.
val largeItems = 20000
val generateE2eLargePack = tasks.register("generateE2eLargePack") {
    val out = layout.buildDirectory.dir("generated/e2e-large")
    val items = largeItems
    inputs.property("items", items)
    outputs.dir(out)
    doLast {
        val root = out.get().asFile
        root.deleteRecursively()
        fun write(path: String, text: String) {
            val file = root.resolve(path)
            file.parentFile.mkdirs()
            file.writeText(text + "\n")
        }
        val lockedRecipes = (0 until 2000).joinToString(", ") { "\"chapters_e2e:large_craft_${2 * it}\"" }
        write(
            "data/chapters/chapters/stages/e2e_large.json",
            "{ \"items\": [\"@minecraft\", \"@chapters_e2e\", \"@ftblibrary\", \"@ftbquests\"], \"recipes\": [$lockedRecipes] }"
        )
        // Also locked above. This stage unlocks it alone.
        write("data/chapters/chapters/stages/e2e_large_one.json", "{ \"items\": [\"chapters_e2e:perf_0\"] }")
        for (i in 0 until items) {
            if (before26) {
                write("assets/chapters_e2e/models/item/perf_$i.json", "{ \"parent\": \"minecraft:item/stick\" }")
            } else {
                write(
                    "assets/chapters_e2e/items/perf_$i.json",
                    "{ \"model\": { \"type\": \"minecraft:model\", \"model\": \"minecraft:item/stick\" } }"
                )
            }
            val input = ingredient("chapters_e2e:perf_${(i + 1) % items}")
            val result = "{ \"id\": \"chapters_e2e:perf_$i\", \"count\": 1 }"
            if (i % 2 == 0) {
                write(
                    "data/chapters_e2e/recipe/large_craft_$i.json",
                    "{ \"type\": \"minecraft:crafting_shapeless\", \"ingredients\": [$input], \"result\": $result }"
                )
            } else {
                write(
                    "data/chapters_e2e/recipe/large_smith_$i.json",
                    "{ \"type\": \"minecraft:smithing_transform\", \"template\": ${ingredient("minecraft:paper")}, " +
                        "\"base\": $input, \"addition\": ${ingredient("minecraft:diamond")}, \"result\": $result }"
                )
            }
        }
    }
}
val e2eLargeSourceSet = sourceSets.create("e2elarge") {
    resources.srcDir(generateE2eLargePack)
}

// Stages of the store page pictures. Same reason: only the gallery runs load them.
val e2eGallerySourceSet = sourceSets.create("e2egallery")

// GameTests for Chapters with no optional mod at all. Its classpath gets the game from addModdingDependenciesTo and
// nothing from the main runtime classpath, which holds KubeJS, JEI and the FTB mods.
val e2eBareSourceSet = sourceSets.create("e2ebare") {
    compileClasspath += sourceSets.main.get().output
    annotatedGameTests()
}

// The other runs use the classpath of main, which has JEI and no EMI. These two hold the mods of the EMI client runs.
val emiClientSourceSet = if (has("emi")) sourceSets.create("e2eemi") else null
val emiJeiClientSourceSet = if (has("emi")) sourceSets.create("e2eemijei") else null
// The same for REI, alone and with JEI.
val reiClientSourceSet = sourceSets.create("e2erei")
val reiJeiClientSourceSet = sourceSets.create("e2ereijei")

/** A server that only runs the GameTests of one namespace. */
fun net.neoforged.moddevgradle.dsl.RunModel.gameTests(namespace: String) {
    server()
    if (before26) {
        systemProperty("neoforge.gameTestServer", "true")
        systemProperty("neoforge.enabledGameTestNamespaces", namespace)
    } else {
        mainClass.set("net.neoforged.fml.startup.GameTestServer")
        // Also keeps the tests of the game out of the run.
        programArguments.addAll("--tests", "$namespace:*")
        systemProperty("neoforge.enableGameTest", "true")
        // AnnotatedGameTests says why a client must not have it.
        systemProperty("chapters.gametests", "true")
    }
}

neoForge {
    version = findProperty("neo")?.toString() ?: runVersion("neo_version")
    listOfNotNull(emiClientSourceSet, emiJeiClientSourceSet, reiClientSourceSet, reiJeiClientSourceSet)
        .forEach(::addModdingDependenciesTo)

    if (before26) {
        parchment {
            minecraftVersion = property("minecraft_version").toString()
            mappingsVersion = "2024.11.17"
        }
    }

    addModdingDependenciesTo(e2eBareSourceSet)

    // Assigned inside mods {} (that block runs immediately) and read by the runs below.
    var chaptersMod: net.neoforged.moddevgradle.dsl.ModModel? = null
    var e2eMod: net.neoforged.moddevgradle.dsl.ModModel? = null
    var e2ePerfMod: net.neoforged.moddevgradle.dsl.ModModel? = null
    var e2eLargeMod: net.neoforged.moddevgradle.dsl.ModModel? = null
    var e2eGalleryMod: net.neoforged.moddevgradle.dsl.ModModel? = null
    var e2eBareMod: net.neoforged.moddevgradle.dsl.ModModel? = null

    mods {
        chaptersMod = create(property("mod_id").toString()) {
            sourceSet(sourceSets.main.get())
        }
        e2eMod = create("chapters_e2e") {
            sourceSet(e2eSourceSet)
        }
        e2ePerfMod = create("chapters_e2e_perf") {
            sourceSet(e2ePerfSourceSet)
        }
        e2eLargeMod = create("chapters_e2e_large") {
            sourceSet(e2eLargeSourceSet)
        }
        e2eGalleryMod = create("chapters_e2e_gallery") {
            sourceSet(e2eGallerySourceSet)
        }
        e2eBareMod = create("chapters_bare") {
            sourceSet(e2eBareSourceSet)
        }
    }

    val chaptersOnly = setOf(chaptersMod!!)
    val withE2e = setOf(chaptersMod!!, e2eMod!!)
    val withPerf = setOf(chaptersMod!!, e2eMod!!, e2ePerfMod!!)
    val withLarge = setOf(chaptersMod!!, e2eMod!!, e2eLargeMod!!)
    val withGallery = setOf(chaptersMod!!, e2eMod!!, e2eGalleryMod!!)

    unitTest {
        enable()
        testedMod = mods.getByName(property("mod_id").toString())
        // Logic unit tests do not need JEI / KubeJS / FTB on the classpath at runtime.
        loadedMods.set(setOf(mods.getByName(property("mod_id").toString())))
    }

    runs {
        create("client") {
            client()
            programArguments.addAll("--username", "Alice")
            loadedMods.set(chaptersOnly)
        }
        create("clientBob") {
            client()
            programArguments.addAll("--username", "Bob")
            gameDirectory = file("run-bob")
            loadedMods.set(chaptersOnly)
        }
        create("server") {
            server()
            loadedMods.set(chaptersOnly)
        }
        create("gameTestServer") {
            gameTests("chapters")
            gameDirectory = file("run-gametest")
            loadedMods.set(withE2e)
        }
        // KubeJS binds tags earlier than the game does, so only a server without it shows when the index is built.
        create("bareGameTestServer") {
            gameTests("chapters_bare")
            sourceSet = e2eBareSourceSet
            gameDirectory = file("run-bare")
            loadedMods.set(setOf(chaptersMod!!, e2eBareMod!!))
        }
        create("clientE2e") {
            client()
            gameDirectory = file("run-e2e")
            programArguments.addAll("--username", "E2E")
            systemProperty("chapters.e2e", "true")
            logLevel.set(org.slf4j.event.Level.DEBUG)
            loadedMods.set(withE2e)
        }
        if (emiClientSourceSet != null && emiJeiClientSourceSet != null) {
            // The harness picks its EMI script when EMI is loaded.
            create("clientE2eEmi") {
                client()
                sourceSet.set(emiClientSourceSet)
                gameDirectory = file("run-e2e-emi")
                programArguments.addAll("--username", "E2E")
                systemProperty("chapters.e2e", "true")
                logLevel.set(org.slf4j.event.Level.DEBUG)
                loadedMods.set(withE2e)
            }
            create("clientE2eEmiJei") {
                client()
                sourceSet.set(emiJeiClientSourceSet)
                gameDirectory = file("run-e2e-emi-jei")
                programArguments.addAll("--username", "E2E")
                systemProperty("chapters.e2e", "true")
                logLevel.set(org.slf4j.event.Level.DEBUG)
                loadedMods.set(withE2e)
            }
        }
        // The harness picks its REI script when REI is loaded.
        mapOf("clientE2eRei" to reiClientSourceSet, "clientE2eReiJei" to reiJeiClientSourceSet).forEach { (run, classpath) ->
            create(run) {
                client()
                sourceSet.set(classpath)
                gameDirectory = file(if (run == "clientE2eRei") "run-e2e-rei" else "run-e2e-rei-jei")
                programArguments.addAll("--username", "E2E")
                systemProperty("chapters.e2e", "true")
                logLevel.set(org.slf4j.event.Level.DEBUG)
                loadedMods.set(withE2e)
            }
        }
        // A client that joins a dedicated server over a real connection. scripts/dedicated-e2e.sh starts both. The server
        // has Chapters without the e2e mod: its locks come from the datapacks of src/e2e/dedicated.
        // The script picks a free one, so that two of them can run at the same time.
        val dedicatedPort = providers.environmentVariable("CHAPTERS_E2E_PORT").getOrElse("25599")
        val dedicatedServerDir = file("run-e2e-dedicated-server")
        create("dedicatedE2eServer") {
            server()
            gameDirectory = dedicatedServerDir
            programArguments.addAll("--nogui", "--port", dedicatedPort)
            jvmArgument("-Xmx2G")
            loadedMods.set(chaptersOnly)
        }
        create("clientE2eDedicated") {
            client()
            gameDirectory = file("run-e2e-dedicated")
            programArguments.addAll("--username", "E2E")
            systemProperty("chapters.e2e", "true")
            systemProperty("chapters.e2e.server", "127.0.0.1:$dedicatedPort")
            systemProperty("chapters.e2e.console", dedicatedServerDir.resolve("console").absolutePath)
            logLevel.set(org.slf4j.event.Level.DEBUG)
            loadedMods.set(withE2e)
        }
        // Same server as gameTestServer, but only the perf namespace and the big pack.
        create("perfGameTestServer") {
            gameTests("chapters_perf")
            gameDirectory = file("run-perf")
            systemProperty("chapters.e2e.perf", "true")
            loadedMods.set(withPerf)
        }
        create("clientPerf") {
            client()
            gameDirectory = file("run-client-perf")
            programArguments.addAll("--username", "Perf")
            systemProperty("chapters.e2e", "true")
            systemProperty("chapters.e2e.perf", "true")
            logLevel.set(org.slf4j.event.Level.DEBUG)
            loadedMods.set(withPerf)
        }
        // How long JEI, EMI and REI take to follow the locks of a large pack. The log level stays at INFO: JEI writes the id
        // of each item it hides to its debug log, which would be timed too.
        fun large(run: String, directory: String, classpath: SourceSet?) = create(run) {
            client()
            if (classpath != null) {
                sourceSet.set(classpath)
            }
            gameDirectory = file(directory)
            programArguments.addAll("--username", "Large")
            jvmArgument("-Xmx4G")
            systemProperty("chapters.e2e", "true")
            systemProperty("chapters.e2e.large", "true")
            systemProperty("chapters.e2e.perf", "true")
            systemProperty("chapters.e2e.perf.items", largeItems.toString())
            loadedMods.set(withLarge)
        }
        large("clientLarge", "run-client-large", null)
        emiClientSourceSet?.let { large("clientLargeEmi", "run-client-large-emi", it) }
        large("clientLargeRei", "run-client-large-rei", reiClientSourceSet)
        // Pictures for the store pages, in <run dir>/screenshots. The size is also in GalleryScript and gallery.yml.
        create("clientGallery") {
            client()
            gameDirectory = file("run-gallery")
            programArguments.addAll("--username", "Steve", "--width", "1920", "--height", "1080")
            systemProperty("chapters.e2e", "true")
            systemProperty("chapters.e2e.gallery", "true")
            loadedMods.set(withGallery)
        }
        if (emiClientSourceSet != null) {
            create("clientGalleryEmi") {
                client()
                sourceSet.set(emiClientSourceSet)
                gameDirectory = file("run-gallery-emi")
                programArguments.addAll("--username", "Steve", "--width", "1920", "--height", "1080")
                systemProperty("chapters.e2e", "true")
                systemProperty("chapters.e2e.gallery", "true")
                loadedMods.set(withGallery)
            }
        }
    }
}

// KubeJS brings this library in its own jar. Its pom also asks for it from jitpack.io, which often refuses CI.
configurations.configureEach {
    exclude(group = "com.github.rtyley")
}

// Chapters with Mekanism, which no other run loads. src/e2emek holds the GameTests and stages, and borrows the players and
// the client harness of src/e2e. The server run has both recipe viewers, the client runs have one each.
if (has("mekanism")) {
    val e2eMekSourceSet = sourceSets.create("e2emek") {
        compileClasspath += sourceSets.main.get().compileClasspath
        compileClasspath += sourceSets.main.get().output
        compileClasspath += e2eSourceSet.output
    }
    val mekJeiClientSourceSet = sourceSets.create("e2emekjei")
    val mekEmiClientSourceSet = sourceSets.create("e2emekemi")
    listOf(e2eMekSourceSet, mekJeiClientSourceSet, mekEmiClientSourceSet).forEach { set ->
        configurations.named(set.runtimeOnlyConfigurationName) { extendsFrom(configurations.runtimeOnly.get()) }
    }
    configurations.named(mekEmiClientSourceSet.runtimeClasspathConfigurationName) {
        exclude(group = "mezz.jei")
        exclude(group = "net.mezzdev.config")
    }
    dependencies {
        val mekanism = "mekanism:Mekanism:${runVersion("mekanism_version")}"
        val emi = "dev.emi:emi-neoforge:${runVersion("emi_version")}"
        "e2emekRuntimeOnly"(mekanism)
        "e2emekRuntimeOnly"(emi)
        "e2emekjeiRuntimeOnly"(mekanism)
        "e2emekemiRuntimeOnly"(mekanism)
        "e2emekemiRuntimeOnly"(emi)
    }
    neoForge {
        addModdingDependenciesTo(e2eMekSourceSet)
        addModdingDependenciesTo(mekJeiClientSourceSet)
        addModdingDependenciesTo(mekEmiClientSourceSet)
        val withMek = setOf(
            mods.getByName(property("mod_id").toString()),
            mods.getByName("chapters_e2e"),
            mods.create("chapters_mek") { sourceSet(e2eMekSourceSet) }
        )
        runs {
            create("mekanismGameTestServer") {
                gameTests("chapters_mek")
                sourceSet = e2eMekSourceSet
                gameDirectory = file("run-mek")
                loadedMods.set(withMek)
            }
            // The harness picks its chemical script when Mekanism is loaded.
            mapOf("clientE2eMek" to mekJeiClientSourceSet, "clientE2eMekEmi" to mekEmiClientSourceSet).forEach { (run, classpath) ->
                create(run) {
                    client()
                    sourceSet = classpath
                    gameDirectory = file(if (run == "clientE2eMek") "run-e2e-mek" else "run-e2e-mek-emi")
                    programArguments.addAll("--username", "E2E")
                    systemProperty("chapters.e2e", "true")
                    logLevel.set(org.slf4j.event.Level.DEBUG)
                    loadedMods.set(withMek)
                }
            }
        }
    }
}

// Chapters with AE2, with Curios and Sophisticated Backpacks, with Accessories, with Create, with two mods it knows nothing
// about, Farmer's Delight and Energized Power, and with Lithium, which stops the ticks of machines that wait: no other run
// loads them. A mod that this Minecraft does not have is left out. One source set each, src/e2eae2, src/e2ecurios, src/e2eaccessories, src/e2ecreate, src/e2efarmers,
// src/e2eenergized and src/e2elithium, with its GameTests and stages, and the players of src/e2e.
val slotModRuns = mapOf(
    "ae2" to "ae2",
    "curios" to "curios",
    "accessories" to "accessories",
    "create" to "create",
    "farmers" to "farmers_delight",
    "energized" to "energized_power",
    "immersive" to "immersiveengineering",
    "lithium" to "lithium"
).filterValues(::has).keys.associateWith { mod ->
    sourceSets.create("e2e$mod") {
        compileClasspath += sourceSets.main.get().compileClasspath
        compileClasspath += sourceSets.main.get().output
        compileClasspath += e2eSourceSet.output
    }.also { set ->
        configurations.named(set.runtimeOnlyConfigurationName) { extendsFrom(configurations.runtimeOnly.get()) }
    }
}
dependencies {
    "e2eae2CompileOnly"("org.appliedenergistics:appliedenergistics2:${property("ae2_version")}")
    "e2eae2RuntimeOnly"("org.appliedenergistics:appliedenergistics2:${runVersion("ae2_version")}")
    "e2eae2RuntimeOnly"("org.appliedenergistics:guideme:${property("guideme_version")}")
    "e2ecuriosCompileOnly"("top.theillusivec4.curios:curios-neoforge:${property("curios_version")}")
    "e2ecuriosRuntimeOnly"("top.theillusivec4.curios:curios-neoforge:${runVersion("curios_version")}")
    "e2ecuriosImplementation"("maven.modrinth:sophisticated-core:${runVersion("sophisticated_core_version")}")
    "e2ecuriosImplementation"("maven.modrinth:sophisticated-backpacks:${runVersion("sophisticated_backpacks_version")}")
    if (has("accessories")) {
        "e2eaccessoriesImplementation"("io.wispforest:accessories-neoforge:${runVersion("accessories_version")}")
    }
    if (has("farmers_delight")) {
        "e2efarmersImplementation"("maven.modrinth:farmers-delight:${runVersion("farmers_delight_version")}")
    }
    if (has("immersiveengineering")) {
        "e2eimmersiveCompileOnly"("maven.modrinth:immersiveengineering:${property("immersiveengineering_version")}")
        "e2eimmersiveRuntimeOnly"("maven.modrinth:immersiveengineering:${runVersion("immersiveengineering_version")}")
    }
    "e2eenergizedImplementation"("maven.modrinth:energized-power:${runVersion("energized_power_version")}")
    "e2elithiumImplementation"("maven.modrinth:lithium:${runVersion("lithium_version")}")
    if (has("create")) {
        // Its jar holds Ponder, Flywheel and Registrate, and its Maven file asks for a dozen mods it only knows how to talk to.
        "e2ecreateCompileOnly"("com.simibubi.create:create-$minecraftVersion:${property("create_version")}") { isTransitive = false }
        "e2ecreateRuntimeOnly"("com.simibubi.create:create-$minecraftVersion:${runVersion("create_version")}") { isTransitive = false }
        // Block entities of Create have a parent class there. When the tests run it comes out of the jar above.
        "e2ecreateCompileOnly"("net.createmod.ponder:ponder-neoforge:${property("ponder_version")}") { isTransitive = false }
    }
}
neoForge {
    slotModRuns.forEach { (mod, set) ->
        addModdingDependenciesTo(set)
        val loaded = setOf(
            mods.getByName(property("mod_id").toString()),
            mods.getByName("chapters_e2e"),
            mods.create("chapters_$mod") { sourceSet(set) }
        )
        runs.create("${mod}GameTestServer") {
            gameTests("chapters_$mod")
            sourceSet = set
            gameDirectory = file("run-$mod")
            loadedMods.set(loaded)
        }
    }
}

// scripts/run-tests.py starts the runs from their launch scripts, without a Gradle for each. What a run loads has to be
// built by then, which the plugin only asks of the run itself.
neoForge.runs.configureEach {
    val run = this
    tasks.matching { it.name == "create${run.name.replaceFirstChar(Char::uppercase)}LaunchScript" }.configureEach {
        dependsOn(run.loadedMods.map { mods -> mods.flatMap { it.modSourceSets.get() }.map { it.output } })
    }
}

tasks.test {
    useJUnitPlatform()
    // PerformanceTest writes its table there.
    systemProperty("chapters.perf.out", layout.buildDirectory.dir("perf").get().asFile.absolutePath)
    // The rules for the code are checked on what this version compiles.
    val sources = if (stonecutter.current.isActive) rootProject.file("src/main/java")
        else layout.buildDirectory.dir("generated/stonecutter/main/java").get().asFile
    inputs.dir(sources).withPropertyName("sources").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("chapters.sources", sources.absolutePath)
}

// Optional runtime mods stay available for runClient/runServer, but unit tests only need Chapters.
listOf("testRuntimeClasspath", "testCompileClasspath").forEach { configName ->
    configurations.named(configName).configure {
        exclude(group = "mezz.jei")
        exclude(group = "net.mezzdev.config")
        exclude(group = "dev.latvian.mods")
        exclude(group = "dev.ftb.mods")
        exclude(group = "dev.architectury")
        exclude(group = "mekanism")
        exclude(group = "org.appliedenergistics")
        exclude(group = "top.theillusivec4.curios")
        exclude(group = "io.wispforest")
        exclude(group = "org.sinytra.forgified-fabric-api")
        exclude(group = "com.simibubi.create")
    }
}

// Same optional mods as the other client runs, plus EMI or REI. The first run of each has no JEI at all.
listOfNotNull(emiClientSourceSet, emiJeiClientSourceSet, reiClientSourceSet, reiJeiClientSourceSet).map { it.name }.forEach { name ->
    configurations.named("${name}RuntimeOnly") { extendsFrom(configurations.runtimeOnly.get()) }
}
listOfNotNull(emiClientSourceSet, reiClientSourceSet).map { it.name }.forEach { name ->
    configurations.named("${name}RuntimeClasspath") {
        exclude(group = "mezz.jei")
        exclude(group = "net.mezzdev.config")
    }
}

/**
 * Symlink each run directory's `kubejs/` to the canonical `kubejs/` at the project root
 * so KubeJS scripts (server_scripts, startup_scripts, client_scripts, config, assets, data)
 * stay in sync between the dedicated server, Alice's client, and Bob's client.
 */
val linkKubejs by tasks.registering {
    group = "chapters dev"
    description = "Symlink run/kubejs and run-bob/kubejs to the shared project-root kubejs/ folder."

    val rootKubejs = rootProject.layout.projectDirectory.dir("kubejs").asFile.toPath()
    val targets = listOf(
        layout.projectDirectory.dir("run").asFile.toPath().resolve("kubejs"),
        layout.projectDirectory.dir("run-bob").asFile.toPath().resolve("kubejs"),
    )

    doLast {
        Files.createDirectories(rootKubejs)
        val rootAbs = rootKubejs.toAbsolutePath().normalize()
        for (link in targets) {
            Files.createDirectories(link.parent)
            val expectedRelative: Path = link.parent.relativize(rootKubejs)

            // Windows + WSL-copied reparse points: exists()/isSymbolicLink() can disagree; always clear first if needed.
            val alreadyOk = try {
                Files.isSymbolicLink(link) && Files.readSymbolicLink(link) == expectedRelative
            } catch (_: Exception) {
                false
            }
            if (alreadyOk) {
                continue
            }

            fun removeLinkOrDir(path: Path) {
                if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(path)) {
                    return
                }
                if (Files.isDirectory(path) && !Files.isSymbolicLink(path)) {
                    path.toFile().deleteRecursively()
                } else {
                    Files.deleteIfExists(path)
                }
            }

            try {
                removeLinkOrDir(link)
            } catch (e: Exception) {
                logger.warn("Could not clear $link before linking: ${e.message}")
            }

            var linked = false
            try {
                Files.createSymbolicLink(link, expectedRelative)
                logger.lifecycle("Linked $link -> $expectedRelative")
                linked = true
            } catch (e: Exception) {
                // Windows often blocks symlinks without Developer Mode; junctions work without elevation.
                if (System.getProperty("os.name").lowercase().contains("windows")) {
                    try {
                        removeLinkOrDir(link)
                        val code = ProcessBuilder("cmd", "/c", "mklink", "/J", link.toAbsolutePath().toString(), rootAbs.toString())
                            .redirectErrorStream(true)
                            .start()
                            .also { it.inputStream.bufferedReader().use { r -> r.lines().forEach { line -> logger.lifecycle(line) } } }
                            .waitFor()
                        if (code == 0) {
                            logger.lifecycle("Junction $link -> $rootAbs")
                            linked = true
                        }
                    } catch (junctionError: Exception) {
                        logger.warn("Junction fallback failed for $link: ${junctionError.message}")
                    }
                }
                if (!linked) {
                    logger.warn("Could not link $link (${e.message}). Ensure $link points at project kubejs/.")
                }
            }
        }
    }
}

tasks.matching { it.name == "runClient" || it.name == "runClientBob" || it.name == "runServer" }
    .configureEach { dependsOn(linkKubejs) }

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.14.1"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.14.1")
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.14.1")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.14.1")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    compileOnly("dev.latvian.mods:kubejs-neoforge:${property("kubejs_version")}")
    runtimeOnly("dev.latvian.mods:kubejs-neoforge:${runVersion("kubejs_version")}")
    runtimeOnly("dev.latvian.mods:rhino:${runVersion("rhino_version")}")
    if (has("better_advanced_tooltips")) {
        // KubeJS 26.1.2-8.0.4 embeds better-advanced-tooltips build.8 (broken ItemStack mixin on 26.1.2).
        // JarJar build.9+ so NeoForge selects the fixed jar over KubeJS's embedded copy for published + dev runs.
        val batVersion = property("better_advanced_tooltips_version").toString()
        jarJar(implementation("dev.latvian.mods:better-advanced-tooltips") {
            version {
                strictly("[2601.1.0-build.9,)")
                prefer(batVersion)
            }
        })
        // These classpaths do not take `implementation`: without this line they get the broken build.8 of KubeJS.
        listOf("e2ereiRuntimeOnly", "e2ereijeiRuntimeOnly").forEach { config ->
            config("dev.latvian.mods:better-advanced-tooltips:$batVersion")
        }
    }
    compileOnly("mezz.jei:jei-$minecraftVersion-neoforge:${property("jei_version")}")
    runtimeOnly("mezz.jei:jei-$minecraftVersion-neoforge:${runVersion("jei_version")}")
    if (has("mezz_config_gui")) {
        val configGui = property("mezz_config_gui_version")
        runtimeOnly("net.mezzdev.config:mezz_config_gui-$minecraftVersion-neoforge:mc$minecraftVersion-$configGui")
    }

    if (has("emi")) {
        // The full jar, not the api one: ChaptersEmiView reads EMI's lists. On the classpath of the EMI client runs only.
        val emi = "dev.emi:emi-neoforge:${property("emi_version")}"
        compileOnly(emi)
        testImplementation(emi)
        listOf("e2eemiRuntimeOnly", "e2eemijeiRuntimeOnly").forEach { config ->
            config("dev.emi:emi-neoforge:${runVersion("emi_version")}")
        }
    }

    // The api jar is enough: ChaptersReiView needs nothing else. The whole mod is on the classpath of the REI client runs.
    compileOnly("me.shedaniel:RoughlyEnoughItems-api-neoforge:${property("roughlyenoughitems_version")}") { isTransitive = false }
    listOf("e2ereiRuntimeOnly", "e2ereijeiRuntimeOnly").forEach { config ->
        config("me.shedaniel:RoughlyEnoughItems-neoforge:${runVersion("roughlyenoughitems_version")}")
        config("me.shedaniel.cloth:cloth-config-neoforge:${property("cloth_config_version")}")
    }

    if (has("mekanism")) {
        // The recipe monitor that every machine shares is not in the api jar of Mekanism.
        compileOnly("mekanism:Mekanism:${property("mekanism_version")}") { isTransitive = false }
    }
    if (has("create")) {
        compileOnly("com.simibubi.create:create-$minecraftVersion:${property("create_version")}") { isTransitive = false }
    }
    if (has("immersiveengineering")) {
        // The queue of its machines is not in the api jar.
        compileOnly("maven.modrinth:immersiveengineering:${property("immersiveengineering_version")}")
    }
    // The terminal is not in the api jar of AE2.
    compileOnly("org.appliedenergistics:appliedenergistics2:${property("ae2_version")}") { isTransitive = false }
    compileOnly("top.theillusivec4.curios:curios-neoforge:${property("curios_version")}") { isTransitive = false }
    if (has("accessories")) {
        compileOnly("io.wispforest:accessories-neoforge:${property("accessories_version")}") { isTransitive = false }
        // The events of Accessories have the types of Fabric.
        compileOnly("org.sinytra.forgified-fabric-api:fabric-api-base:${property("fabric_api_base_version")}") { isTransitive = false }
    }

    compileOnly("maven.modrinth:jade:${property("jade_version")}")
    runtimeOnly("maven.modrinth:jade:${runVersion("jade_version")}")

    val architectury = "dev.architectury:architectury-neoforge:${property("architectury_version")}"
    if (before26) {
        // FTB Library needs it.
        compileOnly(architectury)
        runtimeOnly(architectury)
    } else {
        // Only the plugins of REI do.
        compileOnly(architectury) { isTransitive = false }
        listOf("e2ereiRuntimeOnly", "e2ereijeiRuntimeOnly").forEach { config -> config(architectury) }
    }
    compileOnly("dev.ftb.mods:ftb-library-neoforge:${property("ftblibrary_version")}")
    compileOnly("dev.ftb.mods:ftb-teams-neoforge:${property("ftbteams_version")}")
    runtimeOnly("dev.ftb.mods:ftb-library-neoforge:${runVersion("ftblibrary_version")}")
    runtimeOnly("dev.ftb.mods:ftb-teams-neoforge:${runVersion("ftbteams_version")}")
    runtimeOnly("dev.ftb.mods:ftb-quests-neoforge:${runVersion("ftbquests_version")}")
    // For the test that claims a real Stage Reward. The mod itself only knows the stages of FTB Library.
    "e2eCompileOnly"("dev.ftb.mods:ftb-quests-neoforge:${property("ftbquests_version")}") { isTransitive = false }
}

tasks.withType<ProcessResources>().configureEach {
    val properties = mapOf(
        "minecraft_version" to project.property("minecraft_version"),
        "lowest_neo_version" to lowestVersions.getProperty("neo_version"),
        "mod_id" to project.property("mod_id"),
        "mod_name" to project.property("mod_name"),
        "mod_version" to project.property("mod_version"),
        "mod_authors" to project.property("mod_authors"),
        "mod_description" to project.property("mod_description")
    )

    inputs.properties(properties)
    inputs.property("java_version", project.property("java_version"))
    filesMatching("META-INF/neoforge.mods.toml") {
        expand(properties)
    }
    // src/ lists every mixin. Those whose class is not in this version leave the list here.
    val sources = sourceSets.main.map { it.java.matching { include("com/gabinx/chapters/mixin/**") } }
    inputs.files(sources).withPropertyName("mixins").withPathSensitivity(PathSensitivity.RELATIVE)
    filesMatching("chapters.mixins.json") {
        val root = "com/gabinx/chapters/mixin/"
        val present = sources.get().files.map { it.invariantSeparatorsPath.substringAfter(root).removeSuffix(".java") }.toSet()
        filter(MixinList::class, "present" to present, "javaVersion" to project.property("java_version").toString())
    }
}

/** chapters.mixins.json for one version: only the mixins that it has, and its Java. */
class MixinList(private val source: Reader) : FilterReader(source) {
    lateinit var present: Set<String>
    lateinit var javaVersion: String
    private val text: StringReader by lazy {
        @Suppress("UNCHECKED_CAST")
        val config = JsonSlurper().parse(source) as MutableMap<String, Any>
        config["compatibilityLevel"] = "JAVA_$javaVersion"
        for (side in listOf("mixins", "client")) {
            config[side] = (config[side] as List<*>).filter { it.toString().replace('.', '/') in present }
        }
        StringReader(JsonOutput.prettyPrint(JsonOutput.toJson(config)) + "\n")
    }

    override fun read() = text.read()
    override fun read(buffer: CharArray, offset: Int, length: Int) = text.read(buffer, offset, length)
}

// release.yml publishes the very jars that its tests built: -PtestedJars=<their folder>. Then nothing is compiled again.
fun published(jar: TaskProvider<out AbstractArchiveTask>): Provider<RegularFile> {
    val folder = findProperty("testedJars")?.toString() ?: return jar.flatMap { it.archiveFile }
    return rootProject.layout.projectDirectory.dir(folder).file(jar.flatMap { it.archiveFileName })
}

publishMods {
    file = published(tasks.jar)
    type = STABLE
    modLoaders.add("neoforge")
    displayName = "${property("mod_name")} ${property("mod_version")} for Minecraft $minecraftVersion"

    val changelogFile = rootProject.file("CHANGELOG.md")
    changelog = if (changelogFile.exists()) {
        changelogFile.readText().substringBefore("\n---\n").trim()
    } else {
        "Release ${property("mod_version")}"
    }

    val modrinthProjectId = findProperty("modrinth_project_id")?.toString()?.takeIf { it.isNotBlank() }
    if (modrinthProjectId != null) {
        modrinth {
            accessToken = providers.environmentVariable("MODRINTH_TOKEN")
            projectId = modrinthProjectId
            minecraftVersions.add(property("minecraft_version").toString())
            // FTB mods are CurseForge-only (no Modrinth projects).
            optional { slug = "jei" }
            if (has("emi")) {
                optional { slug = "emi" }
            }
            optional { slug = "rei" }
            optional { slug = "kubejs" }
            if (has("mekanism")) {
                optional { slug = "mekanism" }
            }
        }
    }

    val curseforgeProjectId = findProperty("curseforge_project_id")?.toString()?.takeIf { it.isNotBlank() }
    if (curseforgeProjectId != null) {
        curseforge {
            accessToken = providers.environmentVariable("CURSEFORGE_TOKEN")
            projectId = curseforgeProjectId
            minecraftVersions.add(property("minecraft_version").toString())
            // Required by CurseForge's environment version group.
            client = true
            server = true
            optional { slug = "jei" }
            if (has("emi")) {
                optional { slug = "emi" }
            }
            optional { slug = "roughly-enough-items" }
            optional { slug = "kubejs" }
            if (has("mekanism")) {
                optional { slug = "mekanism" }
            }
            optional { slug = "ftb-library-forge" }
            optional { slug = "ftb-teams-forge" }
            optional { slug = "ftb-quests-forge" }
        }
    }
}

// The pages of the API for other mods, in the documentation site and next to the jar on Maven.
val apiJavadoc = tasks.register<Javadoc>("apiJavadoc") {
    group = "documentation"
    description = "Javadoc of com.gabinx.chapters.api, the only stable packages."
    val main = sourceSets.main.get()
    source = main.java.matching { include("com/gabinx/chapters/api/**") }
    classpath = main.compileClasspath + main.output
    setDestinationDir(layout.buildDirectory.dir("docs/api").get().asFile)
    title = "Chapters API"
    (options as StandardJavadocDocletOptions).apply {
        encoding = "UTF-8"
        addStringOption("Xdoclint:all,-missing", "-quiet")
        addBooleanOption("notimestamp", true)
    }
}
val apiJavadocJar = tasks.register<Jar>("apiJavadocJar") {
    archiveClassifier = "javadoc"
    from(apiJavadoc)
}
val mainSourcesJar = tasks.register<Jar>("mainSourcesJar") {
    archiveClassifier = "sources"
    from(sourceSets.main.get().allSource)
}

// GitHub Packages, for mods that compile against Chapters. Three files and not the "java" component: its pom would make
// every mod of the dev runs (JEI, KubeJS, FTB) a dependency.
publishing {
    publications.create<MavenPublication>("mod") {
        artifactId = property("mod_id").toString()
        artifact(published(tasks.jar)) { extension = "jar" }
        artifact(published(mainSourcesJar)) { classifier = "sources"; extension = "jar" }
        artifact(published(apiJavadocJar)) { classifier = "javadoc"; extension = "jar" }
        pom {
            name = property("mod_name").toString()
            description = property("mod_description").toString()
            url = "https://github.com/GabinFqt/chapters"
            licenses {
                license {
                    name = "MIT"
                    url = "https://github.com/GabinFqt/chapters/blob/main/LICENSE"
                }
            }
            scm { url = "https://github.com/GabinFqt/chapters" }
        }
    }
    // Only release.yml publishes, on a version tag. Anywhere else there is no repository to publish to.
    if (providers.environmentVariable("GITHUB_ACTIONS").orNull == "true") {
        repositories.maven("https://maven.pkg.github.com/GabinFqt/chapters") {
            name = "GitHubPackages"
            credentials {
                username = providers.environmentVariable("GITHUB_ACTOR").orNull
                password = providers.environmentVariable("GITHUB_TOKEN").orNull
            }
        }
    }
}
