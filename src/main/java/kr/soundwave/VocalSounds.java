package kr.soundwave;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** tools/gen_vocal_sounds.py 로 합성한 보컬 소리 */
public final class VocalSounds {
	public static final String[] NOTE_NAMES = {"A4", "C5", "D5", "E5"};
	public static final SoundEvent[] NOTE = new SoundEvent[4];
	public static SoundEvent SHOUT;
	public static SoundEvent HIGH_CHARGE;
	public static SoundEvent HIGH_RELEASE;
	public static SoundEvent SOLO;
	public static SoundEvent INSPECT;

	private VocalSounds() {
	}

	private static SoundEvent sound(String name) {
		Identifier id = SoundwaveMod.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	static void register() {
		for (int i = 0; i < NOTE.length; i++) {
			NOTE[i] = sound("vocal_note_" + (i + 1));
		}
		SHOUT = sound("vocal_shout");
		HIGH_CHARGE = sound("vocal_high_charge");
		HIGH_RELEASE = sound("vocal_high_release");
		SOLO = sound("vocal_solo");
		INSPECT = sound("vocal_inspect");
	}
}
