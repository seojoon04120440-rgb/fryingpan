package com.forearm_saw_gauntlet.registry;

import com.forearm_saw_gauntlet.ForearmSawGauntletMod;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
	public static final SoundEvent PISTON_EXTEND = create("piston_extend");
	public static final SoundEvent RATCHET_DEPLOY = create("ratchet_deploy");
	public static final SoundEvent RETRACT = create("retract");
	public static final SoundEvent SAW_SWING = create("saw_swing");
	public static final SoundEvent SAW_HIT = create("saw_hit");
	public static final SoundEvent DASH_IMPACT = create("dash_impact");
	public static final SoundEvent OVERLOAD_CHARGE = create("overload_charge");
	public static final SoundEvent OVERLOAD_BLAST = create("overload_blast");

	private ModSounds() {
	}

	private static SoundEvent create(String name) {
		Identifier id = ForearmSawGauntletMod.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	public static void register() {
	}
}
