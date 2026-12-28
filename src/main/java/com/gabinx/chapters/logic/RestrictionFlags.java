package com.gabinx.chapters.logic;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Per-entry / per-stage toggles for lock behaviours, one bit per {@link Restriction}. Every flag defaults to
 * {@code true} so stages without an explicit {@code restrictions} object keep full enforcement.
 */
public record RestrictionFlags(int bits) {
    public static final RestrictionFlags ALL = new RestrictionFlags((1 << Restriction.values().length) - 1);

    public boolean allows(Restriction restriction) {
        return (bits & restriction.mask()) == restriction.mask();
    }

    /**
     * OR-merge: a restriction stays enabled if either side enables it. Merges the effective values: one side's craft
     * flag must not turn on the other side's station flag.
     */
    public RestrictionFlags or(RestrictionFlags other) {
        return new RestrictionFlags(effectiveBits() | other.effectiveBits());
    }

    private int effectiveBits() {
        int effective = 0;
        for (Restriction restriction : Restriction.values()) {
            if (allows(restriction)) {
                effective |= restriction.bit();
            }
        }
        return effective;
    }

    /**
     * Applies optional boolean overrides from a JSON object (stage defaults or entry object).
     * Missing keys leave the base value unchanged.
     */
    public RestrictionFlags withOverrides(JsonObject json) {
        int next = bits;
        for (Restriction restriction : Restriction.values()) {
            for (String key : restriction.keys()) {
                JsonElement value = json.get(key);
                if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) {
                    next = value.getAsBoolean() ? next | restriction.bit() : next & ~restriction.bit();
                    // With both names in one object, the current one counts.
                    break;
                }
            }
        }
        return new RestrictionFlags(next);
    }

    public static RestrictionFlags fromJson(JsonObject json) {
        return ALL.withOverrides(json);
    }
}
