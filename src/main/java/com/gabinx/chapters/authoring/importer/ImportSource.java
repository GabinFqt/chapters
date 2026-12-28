package com.gabinx.chapters.authoring.importer;

import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.function.Predicate;

/**
 * The stage mods whose files {@code /chapters import} reads. Each format was read in the documentation and the source
 * code of the mod, in the version that the class of its reader names.
 */
public enum ImportSource {
    STAGELOCK("stagelock", "Stagelock", "stagelock", null) {
        @Override
        public StageImport read(Map<String, String> files, Predicate<ResourceLocation> isBlock) {
            return new StagelockReader().read(files);
        }
    },
    HISTORY_STAGES("historystages", "History Stages", null, "historystages") {
        @Override
        public StageImport read(Map<String, String> files, Predicate<ResourceLocation> isBlock) {
            return new HistoryStagesReader(isBlock).read(files);
        }
    },
    PROGRESSIVE_STAGES("progressivestages", "ProgressiveStages", "progressivestages/stages", "progressivestages/stages") {
        @Override
        public StageImport read(Map<String, String> files, Predicate<ResourceLocation> isBlock) {
            return new ProgressiveStagesReader(isBlock).read(files);
        }
    };

    private final String id;
    private final String title;
    private final String dataFolder;
    private final String configFolder;

    ImportSource(String id, String title, String dataFolder, String configFolder) {
        this.id = id;
        this.title = title;
        this.dataFolder = dataFolder;
        this.configFolder = configFolder;
    }

    /** Its mod id. */
    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    /** Folder below {@code data/<namespace>/} in the datapacks, or {@code null}. */
    public String dataFolder() {
        return dataFolder;
    }

    /** Folder below {@code config/}, or {@code null}. */
    public String configFolder() {
        return configFolder;
    }

    /**
     * @param files   path → text. A path starts with {@code data/<namespace>/} for a datapack, else it is inside the
     *                {@link #configFolder}
     * @param isBlock whether the game has this block
     */
    public abstract StageImport read(Map<String, String> files, Predicate<ResourceLocation> isBlock);
}
