package net.dvmn2.nbtmanager.client.gui.tab;

import net.dvmn2.nbtmanager.client.network.EffectEntry;

/** Mutable draft of one potion effect row. */
final class EffectDraft {

    private static final String DEFAULT_EFFECT = "minecraft:speed";
    private static final String DEFAULT_DURATION = "600";
    private static final String DEFAULT_AMPLIFIER = "0";

    String type;
    String duration;
    String amplifier;
    boolean ambient;
    boolean particles;
    boolean icon;

    private EffectDraft(String type, String duration, String amplifier, boolean ambient, boolean particles,
            boolean icon) {
        this.type = type;
        this.duration = duration;
        this.amplifier = amplifier;
        this.ambient = ambient;
        this.particles = particles;
        this.icon = icon;
    }

    static EffectDraft of(EffectEntry entry) {
        return new EffectDraft(entry.type(), String.valueOf(entry.duration()), String.valueOf(entry.amplifier()),
                entry.ambient(), entry.particles(), entry.icon());
    }

    /** Returns a new effect with the usual defaults: ten seconds of speed with particles and icon. */
    static EffectDraft blank() {
        return new EffectDraft(DEFAULT_EFFECT, DEFAULT_DURATION, DEFAULT_AMPLIFIER, false, true, true);
    }
}
