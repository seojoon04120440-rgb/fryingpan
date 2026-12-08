package kr.soundwave;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** tools/gen_sax_sounds.py 로 합성한 알토 색소폰 소리 */
public final class AltoSaxSounds {
	public static final String[] STACCATO_NAMES = {"A4", "C5", "D5", "E5"};
	public static final SoundEvent[] STACCATO = new SoundEvent[4];
	public static SoundEvent BLAST;
	public static SoundEvent CHARGE;
	public static SoundEvent WAVE;
	public static SoundEvent SOLO;
	public static SoundEvent INSPECT;

	private AltoSaxSounds() {
	}

	private static SoundEvent sound(String name) {
		Identifier id = SoundwaveMod.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	static void register() {
		for (int i = 0; i < STACCATO.length; i++) {
			STACCATO[i] = sound("alto_sax_staccato_" + (i + 1));
		}
		BLAST = sound("alto_sax_blast");
		CHARGE = sound("alto_sax_charge");
		WAVE = sound("alto_sax_wave");
		SOLO = sound("alto_sax_solo");
		INSPECT = sound("alto_sax_inspect");
	}
}
