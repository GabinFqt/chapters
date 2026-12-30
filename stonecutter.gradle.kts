plugins {
    id("dev.kikugie.stonecutter")
    id("com.diffplug.spotless") version "8.12.0"
    // Named here, so that the projects of the versions share one copy of them.
    id("net.neoforged.moddev") version "2.0.152" apply false
    id("me.modmuss50.mod-publish-plugin") version "2.2.0" apply false
}

// The version that src/ is written for now. Commit only with the one of settings.gradle.kts:
// ./gradlew "Reset active project"
stonecutter active "1.21.1"

stonecutter parameters {
    val from26 = current.parsed >= "26"

    // What only one line of Minecraft has. These files stay out of the build of the others, and a mixin of them out of
    // chapters.mixins.json (build.gradle.kts). A mod has its own folder, and comes back with its line in
    // versions/<minecraft>/gradle.properties.
    fun without(mod: String) = node.project.findProperty("${mod}_version") == null
    val code = "com/gabinx/chapters"
    for (mod in listOf("accessories", "create", "emi", "immersiveengineering", "mekanism")) {
        files.disable(without(mod), "$code/compat/$mod/**", "$code/mixin/compat/$mod/**")
    }
    files.disable(without("emi"), "$code/e2e/client/Emi*.java", "$code/e2e/client/GalleryScript.java")
    files.disable(without("mekanism"), "$code/e2e/client/ChemicalScript.java")
    files.disable(
        from26,
        "$code/compat/MachineRecipe.java",
        "$code/event/CauldronHandler.java",
        "$code/logic/HeldRefusal.java",
        "$code/logic/HeldRefusalTest.java",
        "$code/mixin/compat/jei/RecipeSlotIngredientsMixin.java",
        "data/chapters/chapters/stages/e2e_end_tag.json",
        "data/chapters/tags/dimension/e2e_end_tag.json"
    )
    files.disable(
        !from26,
        "$code/compat/ftb/BroughtToParties.java",
        "$code/mixin/CauldronInteractionsMixin.java",
        "$code/mixin/PiercingWeaponMixin.java",
        "$code/mixin/RecipeMapMixin.java",
        "$code/mixin/TransferFluidUtilMixin.java"
    )

    // What Minecraft 26 only calls by another name. Write the name of 1.21 in src/: it is replaced for the others.
    // What works in another way has both forms in the code instead, between //? if <26 { and //?}.
    replacements.string(from26) {
        replace("net.minecraft.gametest.framework.GameTest;", "com.gabinx.chapters.e2e.annotated.GameTest;")
        replace("net.neoforged.neoforge.gametest.GameTestHolder;", "com.gabinx.chapters.e2e.annotated.GameTestHolder;")
        replace("net.neoforged.neoforge.gametest.PrefixGameTestTemplate;", "com.gabinx.chapters.e2e.annotated.PrefixGameTestTemplate;")
        replace("ClickType", "ContainerInput")
        replace("clickType", "containerInput")
        replace("MobSpawnType", "EntitySpawnReason")
        replace("getMinBuildHeight", "getMinY")
        replace("AddReloadListenerEvent", "AddServerReloadListenersEvent")
        replace("context.getParamOrNull(", "context.getOptionalParameter(")
        replace("net.minecraft.Util;", "net.minecraft.util.Util;")
        replace("net.neoforged.neoforge.common.util.TriState", "net.minecraft.util.TriState")
        replace("net.minecraft.world.level.GameRules;", "net.minecraft.world.level.gamerules.GameRules;")
        replace("net.minecraft.world.entity.projectile.Arrow;", "net.minecraft.world.entity.projectile.arrow.Arrow;")
        replace("net.minecraft.world.entity.projectile.AbstractArrow;", "net.minecraft.world.entity.projectile.arrow.AbstractArrow;")
        replace("net.minecraft.world.entity.projectile.ThrownEnderpearl;", "net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;")
        replace("net.minecraft.world.entity.animal.Cow;", "net.minecraft.world.entity.animal.cow.Cow;")
        replace("net.minecraft.world.entity.animal.MushroomCow;", "net.minecraft.world.entity.animal.cow.MushroomCow;")
        replace("net.minecraft.world.entity.animal.Pig;", "net.minecraft.world.entity.animal.pig.Pig;")
        replace("net.minecraft.world.entity.animal.Wolf;", "net.minecraft.world.entity.animal.wolf.Wolf;")
        replace("net.minecraft.world.entity.monster.Pillager;", "net.minecraft.world.entity.monster.illager.Pillager;")
        replace("net.minecraft.world.entity.vehicle.MinecartHopper;", "net.minecraft.world.entity.vehicle.minecart.MinecartHopper;")
        replace("net.minecraft.world.entity.vehicle.MinecartChest;", "net.minecraft.world.entity.vehicle.minecart.MinecartChest;")
        replace("net.minecraft.world.entity.npc.AbstractVillager;", "net.minecraft.world.entity.npc.villager.AbstractVillager;")
        replace("net.minecraft.world.entity.npc.VillagerDataHolder;", "net.minecraft.world.entity.npc.villager.VillagerDataHolder;")
        replace("net.minecraft.advancements.critereon.", "net.minecraft.advancements.criterion.")
        replace("GuiGraphics", "GuiGraphicsExtractor")
        replace("getGameProfile().getName()", "getGameProfile().name()")
        replace("dimension().location()", "dimension().identifier()")
        replace("registry.key().location()", "registry.key().identifier()")
        replace("ResourceKey::location", "ResourceKey::identifier")
        replace("BuiltInRegistries.ITEM.get(", "BuiltInRegistries.ITEM.getValue(")
        replace("BuiltInRegistries.FLUID.get(", "BuiltInRegistries.FLUID.getValue(")
        replace("BuiltInRegistries.BLOCK.get(", "BuiltInRegistries.BLOCK.getValue(")
        replace("new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, ", "new ClickEvent.CopyToClipboard(")
        replace("new ClickEvent(ClickEvent.Action.RUN_COMMAND, ", "new ClickEvent.RunCommand(")
        replace("new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, ", "new ClickEvent.SuggestCommand(")
        replace("new HoverEvent(HoverEvent.Action.SHOW_TEXT, ", "new HoverEvent.ShowText(")
        replace("FMLEnvironment.dist ", "FMLEnvironment.getDist() ")
        replace("player.hasPermissions(2)", "player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)")
        replace("server.overworld().getDataStorage()", "server.getDataStorage()")
        replace("level.getRecipeManager()", "level.recipeAccess()")
        replace("getLevel().getRecipeManager()", "getLevel().recipeAccess()")
        replace("registryOrThrow", "lookupOrThrow")
        replace("server.tell(new TickTask", "server.schedule(new TickTask")
        replace("minecraft.tell(", "minecraft.execute(")
        replace(".moveTo(", ".snapTo(")
        replace("getMaxBuildHeight", "getMaxY")
        replace("getProfileCache()", "services().nameToIdCache()")
        replace("chunk.toLong()", "chunk.pack()")
        replace("EnchantedBookItem.createForEnchantment", "EnchantmentHelper.createBook")
    }
    replacements.string(from26) {
        include("com/gabinx/chapters/compat/jei/**")
        replace("mezz.jei.api.recipe.RecipeType;", "mezz.jei.api.recipe.types.IRecipeType;")
        replace(" RecipeType<", " IRecipeType<")
        replace("(RecipeType<", "(IRecipeType<")
        replace("<RecipeType<", "<IRecipeType<")
    }
    // Not in the CategoryIdentifier of REI.
    replacements.regex(from26) {
        replace("(?<!Category)ResourceLocation", "Identifier", "(?<!Category)Identifier", "ResourceLocation")
    }
    // The id of a recipe has become a key.
    val recipes = "recipe|holder|found|furnaceRecipe|getRecipeUsed\\(\\)|\\(\\(RecipeHolder<\\?>\\) recipe\\)"
    replacements.regex(from26) {
        replace(
            "\\b($recipes)\\.id\\(\\)(?!\\.identifier)", "$1.id().identifier()",
            "\\b($recipes)\\.id\\(\\)\\.identifier\\(\\)", "$1.id()"
        )
    }
}

repositories {
    mavenCentral()
}

// The style the code already has. `./gradlew spotlessApply` fixes what `build` complains about. It leaves line breaks to
// the author: a formatter that also owns those would rewrite a third of the files.
fun hasVersionedImports(file: File) = file.useLines { lines ->
    lines.takeWhile { !it.startsWith("/**") && !it.startsWith("public ") }.any { it.startsWith("//?") }
}
// Stonecutter has made a comment of the files that this version does not have, and writes them its own way.
fun isLeftOut(file: File) = file.useLines { it.firstOrNull().orEmpty().startsWith("/*!stonecutter-disabled") }
val javaSources = (fileTree("src") { include("*/java/**/*.java") }).filter { !isLeftOut(it) }
spotless {
    java {
        target(javaSources.filter { !hasVersionedImports(it) })
        importOrder("", "java|javax", "\\#")
        removeUnusedImports()
        leadingTabsToSpaces(4)
        trimTrailingWhitespace()
        endWithNewline()
    }
    // Their imports of one version sit in a block of their own, which the two steps for imports would break up.
    format("versionedJava") {
        target(javaSources.filter { hasVersionedImports(it) })
        leadingTabsToSpaces(4)
        trimTrailingWhitespace()
        endWithNewline()
    }
}
