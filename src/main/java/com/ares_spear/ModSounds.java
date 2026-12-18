package com.ares_spear;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;

public final class ModSounds {
    public static final SoundEvent SPEAR_THRUST = register("spear_thrust");
    public static final SoundEvent BLOODLUST_ASCENSION = register("bloodlust_ascension");
    public static final SoundEvent WARS_ROAR = register("wars_roar");
    public static final SoundEvent METEOR_SLAM = register("meteor_slam");
    public static final SoundEvent EXECUTION_BURST = register("execution_burst");
    public static final SoundEvent RITUAL_LIGHTNING = register("ritual_lightning");
    public static final SoundEvent RITUAL_CLAIM = register("ritual_claim");
    public static final SoundEvent RITUAL_OMEN = register("ritual_omen");
    public static final SoundEvent GUARD_BREAK = register("guard_break");

    private ModSounds() {}

    private static SoundEvent register(String name) {
        var id = AresSpearMod.id(name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void register() {
        // static init
    }
}
