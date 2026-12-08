package kr.soundwave;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** tools/gen_drum_sounds.py 로 합성한 드럼 소리 */
public final class DrumSounds {
	/** 그루브 한 바퀴: 킥 → 하이햇 → 스네어 → 하이햇 */
	public static final String[] BEAT_NAMES = {"KICK", "HAT", "SNARE", "HAT"};
	public static SoundEvent KICK;
	public static SoundEvent SNARE;
	public static SoundEvent HIHAT;
	public static SoundEvent TOM;
	public static SoundEvent CRASH;
	public static SoundEvent ROLL;
	public static SoundEvent CHOKE;
	public static SoundEvent STICK;
	public static SoundEvent STICK_COUNT;
	public static SoundEvent SOLO;

	private DrumSounds() {
	}

	private static SoundEvent sound(String name) {
		Identifier id = SoundwaveMod.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	static void register() {
		KICK = sound("drum_kick");
		SNARE = sound("drum_snare");
		HIHAT = sound("drum_hihat");
		TOM = sound("drum_tom");
		CRASH = sound("drum_crash");
		ROLL = sound("drum_roll");
		CHOKE = sound("drum_choke");
		STICK = sound("drum_stick");
		STICK_COUNT = sound("drum_stick_count");
		SOLO = sound("drum_solo");
	}
}
