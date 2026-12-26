package kr.hwando.registry;

import kr.hwando.HwandoArt;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
	/** 스릉 */
	public static final SoundEvent DRAW = create("hwando.draw");
	/** 스르륵, 찰칵. 소리 파일의 0.4초 지점에서 칼이 박힌다. */
	public static final SoundEvent SHEATHE = create("hwando.sheathe");
	public static final SoundEvent SLASH = create("hwando.slash");
	public static final SoundEvent GUARD = create("hwando.guard");
	public static final SoundEvent GUARD_BREAK = create("hwando.guard_break");

	private ModSounds() {
	}

	private static SoundEvent create(String path) {
		return SoundEvent.of(HwandoArt.id(path));
	}

	public static void register() {
		for (SoundEvent sound : new SoundEvent[]{DRAW, SHEATHE, SLASH, GUARD, GUARD_BREAK}) {
			Identifier id = sound.getId();
			Registry.register(Registries.SOUND_EVENT, id, sound);
		}
	}
}
