package kr.soundwave;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** tools/gen_sounds.py 로 합성한 디스토션 기타 소리 */
public final class GuitarSounds {
	/** E5, G5, A5, C5, D5, B5 */
	public static final String[] CHORD_NAMES = {"E5", "G5", "A5", "C5", "D5", "B5"};
	public static final SoundEvent[] POWER_CHORDS = new SoundEvent[6];
	public static SoundEvent PINCH_HARMONIC;
	public static SoundEvent PALM_MUTE_CHUG;
	public static SoundEvent CHOKE_BEND;
	public static SoundEvent OVERDRIVE_SOLO;
	public static SoundEvent TUNE;
	public static SoundEvent CHECK_STRUM;

	private GuitarSounds() {
	}

	private static SoundEvent sound(String name) {
		Identifier id = SoundwaveMod.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	static void register() {
		for (int i = 0; i < POWER_CHORDS.length; i++) {
			POWER_CHORDS[i] = sound("power_chord_" + (i + 1));
		}
		PINCH_HARMONIC = sound("pinch_harmonic");
		PALM_MUTE_CHUG = sound("palm_mute_chug");
		CHOKE_BEND = sound("choke_bend");
		OVERDRIVE_SOLO = sound("overdrive_solo");
		TUNE = sound("guitar_tune");
		CHECK_STRUM = sound("guitar_check_strum");
	}
}
