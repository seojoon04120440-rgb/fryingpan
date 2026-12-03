package kr.soundwave;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** tools/gen_bass_sounds.py 로 합성한 베이스 소리 */
public final class BassSounds {
	public static final String[] NOTE_NAMES = {"E1", "G1", "A1", "C2", "D2", "B1"};
	public static final SoundEvent[] GROOVES = new SoundEvent[6];
	public static SoundEvent SLAP_POP;
	public static SoundEvent SLAP_HIT;
	public static SoundEvent SUB_DROP;
	public static SoundEvent SLAP_SOLO;
	public static SoundEvent TUNE;
	public static SoundEvent CHECK_SLAP;

	private BassSounds() {
	}

	private static SoundEvent sound(String name) {
		Identifier id = SoundwaveMod.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	static void register() {
		for (int i = 0; i < GROOVES.length; i++) {
			GROOVES[i] = sound("bass_groove_" + (i + 1));
		}
		SLAP_POP = sound("bass_slap_pop");
		SLAP_HIT = sound("bass_slap_hit");
		SUB_DROP = sound("bass_sub_drop");
		SLAP_SOLO = sound("bass_slap_solo");
		TUNE = sound("bass_tune");
		CHECK_SLAP = sound("bass_check_slap");
	}
}
