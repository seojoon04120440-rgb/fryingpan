package kr.soundwave;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** tools/gen_dj_sounds.py 로 합성한 DJ 소리 */
public final class DjSounds {
	/** 4연타 레이어: 킥, 킥 + 클랩, 신스 찹, 코드 샷 */
	public static final String[] PAD_NAMES = {"KICK", "CLAP", "CHOP", "CHORD"};
	public static final SoundEvent[] PAD = new SoundEvent[4];
	public static SoundEvent SCRATCH;
	public static SoundEvent BUILDUP;
	public static SoundEvent DROP;
	public static SoundEvent SOLO;
	public static SoundEvent INSPECT;

	private DjSounds() {
	}

	private static SoundEvent sound(String name) {
		Identifier id = SoundwaveMod.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	static void register() {
		for (int i = 0; i < PAD.length; i++) {
			PAD[i] = sound("dj_pad_" + (i + 1));
		}
		SCRATCH = sound("dj_scratch");
		BUILDUP = sound("dj_buildup");
		DROP = sound("dj_drop");
		SOLO = sound("dj_solo");
		INSPECT = sound("dj_inspect");
	}
}
