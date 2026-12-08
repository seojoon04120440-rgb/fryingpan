package kr.soundwave;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** tools/gen_violin_sounds.py 로 합성한 바이올린 소리 */
public final class ViolinSounds {
	public static final String[] SPICCATO_NAMES = {"D5", "F#5", "A5", "D6"};
	public static final SoundEvent[] SPICCATO = new SoundEvent[4];
	public static SoundEvent PIZZICATO;
	public static SoundEvent LEGATO_CHARGE;
	public static SoundEvent LEGATO_RELEASE;
	public static SoundEvent TUNE;
	public static SoundEvent SOLO;

	private ViolinSounds() {
	}

	private static SoundEvent sound(String name) {
		Identifier id = SoundwaveMod.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	static void register() {
		for (int i = 0; i < SPICCATO.length; i++) {
			SPICCATO[i] = sound("violin_spiccato_" + (i + 1));
		}
		PIZZICATO = sound("violin_pizzicato");
		LEGATO_CHARGE = sound("violin_legato_charge");
		LEGATO_RELEASE = sound("violin_legato_release");
		TUNE = sound("violin_tune");
		SOLO = sound("violin_solo");
	}
}
