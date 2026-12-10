package kr.relic.registry;

import kr.relic.RelicMod;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;

/** 효과음 (tools/gen_sounds.py 로 합성한 ogg, assets/relicblade/sounds.json) */
public final class RelicSounds {
	/** 꽂힌 검의 부팅 대기음 (낮은 웅웅 + 띠-띠) */
	public static SoundEvent BOOT_WAIT;
	/** 기계 재가동 (발도 순간) */
	public static SoundEvent BOOT_UP;
	/** 바위가 갈라지는 소리 */
	public static SoundEvent STONE_CRACK;
	/** 검이 바위에서 뜯겨 나옴 */
	public static SoundEvent DRAW_RIP;
	/** 대사 한 줄이 시작될 때 짧은 전자음 */
	public static SoundEvent VOICE_BLIP;
	/** 목검의 둔탁한 타격 */
	public static SoundEvent CRUDE_THUNK;
	/** 헛스윙 바람 */
	public static SoundEvent WHIFF;
	/** 패링 성공 */
	public static SoundEvent PARRY_CLANG;
	/** 3타 검기 */
	public static SoundEvent WAVE_SLASH;
	/** 진화 충전 / 폭발 */
	public static SoundEvent EVOLVE_CHARGE;
	public static SoundEvent EVOLVE_BURST;
	/** Lv.3 대시 참격 / 에너지 파동 */
	public static SoundEvent DASH;
	public static SoundEvent PULSE;
	/** Lv.4 궁극기 (분기별) */
	public static SoundEvent ULT_FURY;
	public static SoundEvent ULT_TEMPO;
	public static SoundEvent ULT_ABSORB;

	private RelicSounds() {
	}

	public static void register() {
		BOOT_WAIT = sound("boot_wait");
		BOOT_UP = sound("boot_up");
		STONE_CRACK = sound("stone_crack");
		DRAW_RIP = sound("draw_rip");
		VOICE_BLIP = sound("voice_blip");
		CRUDE_THUNK = sound("crude_thunk");
		WHIFF = sound("whiff");
		PARRY_CLANG = sound("parry_clang");
		WAVE_SLASH = sound("wave_slash");
		EVOLVE_CHARGE = sound("evolve_charge");
		EVOLVE_BURST = sound("evolve_burst");
		DASH = sound("dash");
		PULSE = sound("pulse");
		ULT_FURY = sound("ult_fury");
		ULT_TEMPO = sound("ult_tempo");
		ULT_ABSORB = sound("ult_absorb");
	}

	private static SoundEvent sound(String name) {
		return Registry.register(Registries.SOUND_EVENT, RelicMod.id(name), SoundEvent.of(RelicMod.id(name)));
	}
}
