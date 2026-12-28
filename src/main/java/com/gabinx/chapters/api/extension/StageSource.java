package com.gabinx.chapters.api.extension;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/**
 * Stages that come from somewhere else than a stage file or a KubeJS script, such as the config of a mod. They work like
 * the others, and one with the id of a stage file replaces it.
 */
public interface StageSource {
    /**
     * Another number each time {@link #stages} would answer something else. Asked once a tick, so it must cost no more
     * than reading a field.
     */
    int revision();

    /** By stage id, what its stage file would hold. Asked when {@link #revision} has changed, and once for each server. */
    Map<ResourceLocation, JsonObject> stages();
}
