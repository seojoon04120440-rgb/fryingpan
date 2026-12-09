package kr.chainsaw;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** 직접 합성한 효과음 (tools/gen_sounds.py) */
public final class CsmSounds {
	public static SoundEvent HEARTBEAT;
	public static SoundEvent CHAINSAW_REV;
	public static SoundEvent CHAINSAW_IDLE;
	public static SoundEvent CHAINSAW_HIT;
	public static SoundEvent CORD_PULL;
	public static SoundEvent LID_BURST;
	public static SoundEvent POCHITA_BARK;

	private CsmSounds() {
	}

	static void register() {
		HEARTBEAT = of("heartbeat");
		CHAINSAW_REV = of("chainsaw_rev");
		CHAINSAW_IDLE = of("chainsaw_idle");
		CHAINSAW_HIT = of("chainsaw_hit");
		CORD_PULL = of("cord_pull");
		LID_BURST = of("lid_burst");
		POCHITA_BARK = of("pochita_bark");
	}

	private static SoundEvent of(String name) {
		Identifier id = ChainsawMod.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}
}
