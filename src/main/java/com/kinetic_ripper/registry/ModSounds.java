package com.kinetic_ripper.registry;

import com.kinetic_ripper.KineticRipperMod;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
	public static final SoundEvent HOOK_SHOOT = create("hook_shoot");
	public static final SoundEvent HOOK_LATCH = create("hook_latch");
	public static final SoundEvent SAW_REV = create("saw_rev");
	public static final SoundEvent SAW_GRIND = create("saw_grind");
	public static final SoundEvent SAW_FINISHER = create("saw_finisher");
	public static final SoundEvent STEAM_VENT = create("steam_vent");
	public static final SoundEvent SAW_OVERDRIVE = create("saw_overdrive");

	private ModSounds() {
	}

	private static SoundEvent create(String name) {
		Identifier id = KineticRipperMod.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	/** RPM 0 → 0.85, RPM 100 → 1.35. */
	public static float pitchFor(float rpm) {
		return 0.85f + rpm / 100f * 0.5f;
	}

	public static void register() {
	}
}
