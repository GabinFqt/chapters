import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path

plugins {
    java
    eclipse
    id("net.neoforged.moddev") version "2.0.141"
    id("me.modmuss50.mod-publish-plugin") version "2.2.0"
    id("com.diffplug.spotless") version "8.12.0"
}

group = property("mod_group_id")!!
version = property("mod_version")!!

base {
    archivesName.set(property("mod_id").toString())
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

val enableMekanism = findProperty("enable_mekanism")?.toString()?.toBoolean() == true

// Dev-only GameTests and the client harness. Not part of the published jar (jar uses source set main).
val e2eSourceSet = sourceSets.create("e2e") {
    compileClasspath += sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().runtimeClasspath
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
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
        write(
            "data/chapters/chapters/stages/e2e_perf_bulk.json",
            "{\n  \"items\": [\n    \"#chapters_e2e:perf_bulk\"\n  ]\n}\n"
        )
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
                  "ingredients": ["chapters_e2e:perf_$input"],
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

// The pack of the large client runs, which time JEI: every item and fluid is locked, and 20 000 recipes make them.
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
            write(
                "assets/chapters_e2e/items/perf_$i.json",
                "{ \"model\": { \"type\": \"minecraft:model\", \"model\": \"minecraft:item/stick\" } }"
            )
            val input = "\"chapters_e2e:perf_${(i + 1) % items}\""
            val result = "{ \"id\": \"chapters_e2e:perf_$i\", \"count\": 1 }"
            if (i % 2 == 0) {
                write(
                    "data/chapters_e2e/recipe/large_craft_$i.json",
                    "{ \"type\": \"minecraft:crafting_shapeless\", \"ingredients\": [$input], \"result\": $result }"
                )
            } else {
                write(
                    "data/chapters_e2e/recipe/large_smith_$i.json",
                    "{ \"type\": \"minecraft:smithing_transform\", \"template\": \"minecraft:paper\", " +
                        "\"base\": $input, \"addition\": \"minecraft:diamond\", \"result\": $result }"
                )
            }
        }
    }
}
val e2eLargeSourceSet = sourceSets.create("e2elarge") {
    resources.srcDir(generateE2eLargePack)
}

// GameTests for Chapters with no optional mod at all. Its classpath gets the game from addModdingDependenciesTo and
// nothing from the main runtime classpath, which holds KubeJS, JEI and the FTB mods.
val e2eBareSourceSet = sourceSets.create("e2ebare") {
    compileClasspath += sourceSets.main.get().output
}

// The other runs use the classpath of main, which has JEI and no REI. These two hold the mods of the REI client runs.
val reiClientSourceSet = sourceSets.create("e2erei")
val reiJeiClientSourceSet = sourceSets.create("e2ereijei")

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
    maven("https://modmaven.dev/") {
        content {
            includeGroup("mekanism")
        }
    }
    maven("https://maven.theillusivec4.top/") {
        content {
            includeGroup("top.theillusivec4.curios")
        }
    }
    maven("https://api.modrinth.com/maven") {
        content {
            includeGroup("maven.modrinth")
        }
    }
    maven("https://maven.ftb.dev/releases") {
        content {
            includeGroup("dev.ftb.mods")
        }
    }
}

neoForge {
    version = property("neo_version").toString()

    addModdingDependenciesTo(e2eBareSourceSet)
    addModdingDependenciesTo(reiClientSourceSet)
    addModdingDependenciesTo(reiJeiClientSourceSet)

    // Assigned inside mods {} (that block runs immediately) and read by the runs below.
    var chaptersMod: net.neoforged.moddevgradle.dsl.ModModel? = null
    var e2eMod: net.neoforged.moddevgradle.dsl.ModModel? = null
    var e2ePerfMod: net.neoforged.moddevgradle.dsl.ModModel? = null
    var e2eLargeMod: net.neoforged.moddevgradle.dsl.ModModel? = null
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
        e2eBareMod = create("chapters_bare") {
            sourceSet(e2eBareSourceSet)
        }
    }

    val chaptersOnly = setOf(chaptersMod!!)
    val withE2e = setOf(chaptersMod!!, e2eMod!!)
    val withPerf = setOf(chaptersMod!!, e2eMod!!, e2ePerfMod!!)
    val withLarge = setOf(chaptersMod!!, e2eMod!!, e2eLargeMod!!)

    unitTest {
        enable()
        testedMod = mods.getByName(property("mod_id").toString())
        loadedMods.set(chaptersOnly)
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
        // net.minecraft.gametest.Main. --tests keeps vanilla instances out of the run.
        create("gameTestServer") {
            server()
            gameDirectory = file("run-gametest")
            mainClass.set("net.neoforged.fml.startup.GameTestServer")
            programArguments.addAll("--tests", "chapters:*")
            systemProperty("neoforge.enableGameTest", "true")
            // Direct test instances are not a synced registry type. Only the headless run registers them.
            systemProperty("chapters.e2e.gametest", "true")
            loadedMods.set(withE2e)
        }
        // An optional mod can bind tags early or rebuild the index again, so only a server without them shows when it is built.
        create("bareGameTestServer") {
            server()
            sourceSet = e2eBareSourceSet
            gameDirectory = file("run-bare")
            mainClass.set("net.neoforged.fml.startup.GameTestServer")
            programArguments.addAll("--tests", "chapters_bare:*")
            systemProperty("neoforge.enableGameTest", "true")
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
        val dedicatedPort = "25599"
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
        // Headless timings. Do not set chapters.e2e.gametest: that would also run the required suite.
        create("perfGameTestServer") {
            server()
            gameDirectory = file("run-perf")
            mainClass.set("net.neoforged.fml.startup.GameTestServer")
            programArguments.addAll("--tests", "chapters:perf_measure")
            systemProperty("neoforge.enableGameTest", "true")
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
        // How long JEI and REI take to follow the locks of a large pack. The log level stays at INFO: JEI writes the id of each
        // item it hides to its debug log, which would be timed too.
        fun large(run: String, directory: String, classpath: SourceSet?) = create(run) {
            client()
            classpath?.let { sourceSet.set(it) }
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
        large("clientLargeRei", "run-client-large-rei", reiClientSourceSet)
    }
}

// The style the code already has. `./gradlew spotlessApply` fixes what `build` complains about. It leaves line breaks to
// the author: a formatter that also owns those would rewrite a third of the files.
spotless {
    java {
        target("src/*/java/**/*.java")
        importOrder("", "java|javax", "\\#")
        removeUnusedImports()
        leadingTabsToSpaces(4)
        trimTrailingWhitespace()
        endWithNewline()
    }
}

// KubeJS brings this library in its own jar. Its pom also asks for it from jitpack.io, which often refuses CI.
configurations.configureEach {
    exclude(group = "com.github.rtyley")
}

// Chapters with AE2, and Chapters with Curios and Sophisticated Backpacks: no other run loads them. One source set each,
// src/e2eae2 and src/e2ecurios, with its GameTests and stages, and the players of src/e2e.
val slotModRuns = listOf("ae2", "curios").associateWith { mod ->
    sourceSets.create("e2e$mod") {
        compileClasspath += sourceSets.main.get().compileClasspath
        compileClasspath += sourceSets.main.get().output
        compileClasspath += e2eSourceSet.output
    }.also { set ->
        configurations.named(set.runtimeOnlyConfigurationName) { extendsFrom(configurations.runtimeOnly.get()) }
    }
}
dependencies {
    "e2eae2Implementation"("org.appliedenergistics:appliedenergistics2:${property("ae2_version")}")
    "e2eae2RuntimeOnly"("org.appliedenergistics:guideme:${property("guideme_version")}")
    "e2ecuriosImplementation"("top.theillusivec4.curios:curios-neoforge:${property("curios_version")}")
    "e2ecuriosImplementation"("maven.modrinth:sophisticated-core:${property("sophisticated_core_version")}")
    "e2ecuriosImplementation"("maven.modrinth:sophisticated-backpacks:${property("sophisticated_backpacks_version")}")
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
            server()
            sourceSet = set
            gameDirectory = file("run-$mod")
            mainClass.set("net.neoforged.fml.startup.GameTestServer")
            programArguments.addAll("--tests", "chapters_$mod:*")
            systemProperty("neoforge.enableGameTest", "true")
            loadedMods.set(loaded)
        }
    }
}

tasks.test {
    useJUnitPlatform()
    // PerformanceTest writes its table there.
    systemProperty("chapters.perf.out", layout.buildDirectory.dir("perf").get().asFile.absolutePath)
}

sourceSets {
    named("main") {
        java {
            if (!enableMekanism) {
                exclude("**/compat/mekanism/**")
                exclude("**/mixin/compat/mekanism/**")
            }
        }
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

    val rootKubejs = layout.projectDirectory.dir("kubejs").asFile.toPath()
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

// Same optional mods as the other client runs, plus REI. The first run has no JEI at all.
listOf("e2erei", "e2ereijei").forEach { name ->
    configurations.named("${name}RuntimeOnly") { extendsFrom(configurations.runtimeOnly.get()) }
}
configurations.named("e2ereiRuntimeClasspath") {
    exclude(group = "mezz.jei")
}

dependencies {
    // Explicit API jar so IDEs (Eclipse JDT / Cursor Java) put JUnit on the test classpath.
    testImplementation(platform("org.junit:junit-bom:5.14.1"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.14.1")
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.14.1")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.14.1")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    compileOnly("dev.latvian.mods:kubejs-neoforge:${property("kubejs_version")}")
    runtimeOnly("dev.latvian.mods:kubejs-neoforge:${property("kubejs_version")}")
    runtimeOnly("dev.latvian.mods:rhino:${property("rhino_version")}")
    // KubeJS 26.1.2-8.0.4 embeds better-advanced-tooltips build.8 (broken ItemStack mixin on 26.1.2).
    // JarJar build.9+ so NeoForge selects the fixed jar over KubeJS's embedded copy for published + dev runs.
    val batVersion = property("better_advanced_tooltips_version").toString()
    jarJar(implementation("dev.latvian.mods:better-advanced-tooltips") {
        version {
            strictly("[2601.1.0-build.9,)")
            prefer(batVersion)
        }
    })
    val minecraftVersion = property("minecraft_version").toString()
    val jeiVersion = property("jei_version").toString()
    compileOnly("mezz.jei:jei-$minecraftVersion-neoforge:$jeiVersion")
    runtimeOnly("mezz.jei:jei-$minecraftVersion-neoforge:$jeiVersion")

    // The api jar is enough: ChaptersReiView needs nothing else. The whole mod is on the classpath of the REI client runs.
    val reiVersion = property("rei_version").toString()
    compileOnly("me.shedaniel:RoughlyEnoughItems-api-neoforge:$reiVersion") { isTransitive = false }
    val architectury = "dev.architectury:architectury-neoforge:${property("architectury_version")}"
    compileOnly(architectury) { isTransitive = false }
    listOf("e2ereiRuntimeOnly", "e2ereijeiRuntimeOnly").forEach { config ->
        config(architectury)
        config("me.shedaniel:RoughlyEnoughItems-neoforge:$reiVersion")
        config("me.shedaniel.cloth:cloth-config-neoforge:${property("cloth_config_version")}")
    }

    if (enableMekanism) {
        val mekanismVersion = property("mekanism_version").toString()
        compileOnly("mekanism:Mekanism:$mekanismVersion:api")
    }
    // The terminal is not in the api jar of AE2.
    compileOnly("org.appliedenergistics:appliedenergistics2:${property("ae2_version")}") { isTransitive = false }
    compileOnly("top.theillusivec4.curios:curios-neoforge:${property("curios_version")}") { isTransitive = false }

    compileOnly("maven.modrinth:jade:${property("jade_version")}")

    val ftbLibraryVersion = property("ftb_library_version").toString()
    val ftbTeamsVersion = property("ftb_teams_version").toString()
    val ftbQuestsVersion = property("ftb_quests_version").toString()
    compileOnly("dev.ftb.mods:ftb-library-neoforge:$ftbLibraryVersion")
    compileOnly("dev.ftb.mods:ftb-teams-neoforge:$ftbTeamsVersion")
    runtimeOnly("dev.ftb.mods:ftb-library-neoforge:$ftbLibraryVersion")
    runtimeOnly("dev.ftb.mods:ftb-teams-neoforge:$ftbTeamsVersion")
    runtimeOnly("dev.ftb.mods:ftb-quests-neoforge:$ftbQuestsVersion")
}

tasks.withType<ProcessResources>().configureEach {
    val properties = mapOf(
        "minecraft_version" to project.property("minecraft_version"),
        "neo_version" to project.property("neo_version"),
        "mod_id" to project.property("mod_id"),
        "mod_name" to project.property("mod_name"),
        "mod_version" to project.property("mod_version"),
        "mod_authors" to project.property("mod_authors"),
        "mod_description" to project.property("mod_description")
    )

    inputs.properties(properties)
    filesMatching("META-INF/neoforge.mods.toml") {
        expand(properties)
    }
}

publishMods {
    file = tasks.jar.flatMap { it.archiveFile }
    type = STABLE
    modLoaders.add("neoforge")
    displayName = "${property("mod_name")} ${property("mod_version")}"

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
            optional { slug = "rei" }
            optional { slug = "kubejs" }
            optional { slug = "mekanism" }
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
            optional { slug = "roughly-enough-items" }
            optional { slug = "kubejs" }
            optional { slug = "mekanism" }
            optional { slug = "ftb-library-forge" }
            optional { slug = "ftb-teams-forge" }
            optional { slug = "ftb-quests-forge" }
        }
    }
}
