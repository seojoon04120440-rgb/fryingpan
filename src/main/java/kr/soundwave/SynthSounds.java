package kr.soundwave;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** tools/gen_synth_sounds.py 로 합성한 신디사이저 소리 */
public final class SynthSounds {
	public static final String[] MINI_NAMES = {"C5", "E5", "G5"};
	public static final String[] LEAD_NAMES = {"A4", "C5", "E5", "A5"};
	public static final SoundEvent[] MINI = new SoundEvent[3];
	public static final SoundEvent[] LEAD = new SoundEvent[4];
	public static SoundEvent CHORD_STAB;
	public static SoundEvent GLISSANDO;
	public static SoundEvent DROP;
	public static SoundEvent CHECK;
	public static SoundEvent SOLO;

	private SynthSounds() {
	}

	private static SoundEvent sound(String name) {
		Identifier id = SoundwaveMod.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	static void register() {
		for (int i = 0; i < MINI.length; i++) {
			MINI[i] = sound("synth_mini_" + (i + 1));
		}
		for (int i = 0; i < LEAD.length; i++) {
			LEAD[i] = sound("synth_lead_" + (i + 1));
		}
		CHORD_STAB = sound("synth_chord_stab");
		GLISSANDO = sound("synth_glissando");
		DROP = sound("synth_drop");
		CHECK = sound("synth_check");
		SOLO = sound("synth_solo");
	}
}
