package com.gabinx.chapters.command;

import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.event.UnenforcedRecipes;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageContentCheck;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.logic.StageRuleCheck;
import com.gabinx.chapters.message.UnknownGrants;
import com.gabinx.chapters.stage.PendingChanges;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything that is wrong with the stages of this server. The last load kept its numbers and wrote the details to the
 * log, so this checks the stages again, with the same rules: the ids in memory, and the stage files as they are now.
 */
record ProblemReport(List<Section> sections) {
    private static final FileToIdConverter FILES = FileToIdConverter.json("chapters/stages");

    /**
     * @param key   end of the translation key of its title
     * @param count problems in it, which can be more than its lines
     */
    record Section(String key, int count, List<String> lines) {
    }

    static ProblemReport read(MinecraftServer server) {
        StageManager stages = StageManager.get();
        StageProblems found = new StageProblems();
        Map<String, String> reasons = checkFiles(server.getResourceManager(), found);
        checkContent(stages.book(), found);

        List<Section> sections = new ArrayList<>();
        add(sections, "files", stages.skippedFiles().stream().map(skipped -> skippedLine(skipped, reasons)).toList());
        List<String> lines = new ArrayList<>(found.lines());
        if (!lines.isEmpty()) {
            // Its own title, which the section already has.
            lines.removeFirst();
        }
        lines.replaceAll(String::strip);
        int onlyInLog = stages.problemCount() - found.count();
        if (onlyInLog > 0) {
            lines.add(onlyInLog + " more, from a script or a file that has changed since: see 'Stage definitions' in the server log");
        }
        if (!lines.isEmpty()) {
            sections.add(new Section("stages", Math.max(found.count(), stages.problemCount()), lines));
        }
        add(sections, "scripts", scriptLines(stages));
        add(sections, "sources", stages.unreadableStages());
        add(sections, "hooks", HookCheck.missingAtStartup().stream().map(HookCheck.Hook::lock).distinct().toList());
        add(sections, "integrations", LoadingProblems.notConnected());
        add(sections, "slower", LoadingProblems.slower());
        add(sections, "unenforced", UnenforcedRecipes.lines());
        add(sections, "grants", UnknownGrants.lines());
        add(sections, "refused", PendingChanges.refused(server));
        return new ProblemReport(sections);
    }

    int count() {
        return sections.stream().mapToInt(Section::count).sum();
    }

    String asText() {
        StringBuilder text = new StringBuilder("Chapters: ").append(count()).append(" problems");
        for (Section section : sections) {
            text.append('\n').append(section.key()).append(": ").append(section.count());
            section.lines().forEach(line -> text.append("\n- ").append(line));
        }
        List<String> seen = UnenforcedRecipes.linesOfSeenMachines();
        if (!seen.isEmpty()) {
            text.append("\nstopped only on the machines that were seen, not counted:");
            seen.forEach(line -> text.append("\n- ").append(line));
        }
        List<String> open = OpenChoices.lines();
        if (!open.isEmpty()) {
            text.append("\nopen by the options of chapters-common.toml, not counted:");
            open.forEach(line -> text.append("\n- ").append(line));
        }
        return text.toString();
    }

    private static void add(List<Section> sections, String key, List<String> lines) {
        if (!lines.isEmpty()) {
            sections.add(new Section(key, lines.size(), lines));
        }
    }

    private static List<String> scriptLines(StageManager stages) {
        List<String> lines = new ArrayList<>(stages.scriptErrors());
        if (stages.mayMissScriptStages()) {
            lines.add("this world has never seen the scripts work, so stages may be missing (what they lock is open)");
        }
        stages.keptScriptStages().forEach(id -> lines.add(id + " is not defined now (it keeps the previous definition)"));
        return lines;
    }

    private static String skippedLine(StageManager.SkippedFile skipped, Map<String, String> reasons) {
        String reason = reasons.get(skipped.file());
        return skipped.file()
                + (skipped.keptStage() ? " (its stage keeps the previous definition): " : " (what it locks is open): ")
                + (reason == null ? "it can be read now, so run /chapters reload" : reason);
    }

    private static void checkContent(StageBook book, StageProblems found) {
        StageContentCheck.check(book.allDefinitions().values(), book.catalog(), found);
        StageRuleCheck.check(book.allDefinitions(), found);
        StageRuleCheck.checkReplaced(book, found);
        StageRuleCheck.checkFlags(book, found);
    }

    /** @return the files that cannot be read as a stage, with the reason */
    private static Map<String, String> checkFiles(ResourceManager resources, StageProblems found) {
        Map<String, String> reasons = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> file : FILES.listMatchingResources(resources).entrySet()) {
            ResourceLocation path = file.getKey();
            try (Reader reader = file.getValue().openAsReader()) {
                JsonElement json = JsonParser.parseReader(reader);
                StageJsonCheck.check(json, found.forStage(FILES.fileToId(path)));
            } catch (IOException | RuntimeException e) {
                reasons.put("data/" + path.getNamespace() + "/" + path.getPath(), String.valueOf(e.getMessage()));
            }
        }
        return reasons;
    }
}
