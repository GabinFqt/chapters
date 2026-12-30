package com.gabinx.chapters.e2e.bare;

import com.gabinx.chapters.e2e.annotated.AnnotatedGameTests;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/** Dev-only mod loaded by the {@code bareGameTestServer} run, which has no {@code chapters_e2e} to register its tests. */
@Mod("chapters_bare")
public final class ChaptersBare {
    public ChaptersBare(IEventBus modBus) {
        modBus.addListener(AnnotatedGameTests::register);
    }
}
