package kr.relic.blade;

/**
 * playerAnimator 전신 모션 목록 (서버와 클라이언트가 번호로 주고받는다).
 * 파일은 assets/relicblade/player_animations/{file}.json, 모션 이름(name)도 file 과 같게 만든다.
 *
 * <p>새 모션 추가: 상수 하나 + json 파일 하나 (tools/gen_player_anims.py 에서 생성).
 * 순서를 바꾸면 번호가 바뀌므로 항상 맨 뒤에 추가한다.
 */
public enum Motion {
	NONE("", false, false),
	// Lv.1 막 휘두르기: 세 가지 중 하나가 무작위로 나온다
	LV1_OVERHEAD("lv1_overhead", true, false),
	LV1_FLAIL("lv1_flail", true, false),
	LV1_BACKHAND("lv1_backhand", true, false),
	/** 헛스윙하고 휘청 */
	LV1_STUMBLE("lv1_stumble", true, false),
	// Lv.2 3단 콤보
	LV2_SLASH_1("lv2_slash_1", true, false),
	LV2_SLASH_2("lv2_slash_2", true, false),
	LV2_SLASH_3("lv2_slash_3", true, false),
	/** 패링 자세 (우클릭을 누르는 동안 반복) */
	LV2_GUARD("lv2_guard", true, true),
	/** 패링 성공 튕겨내기 */
	LV2_PARRY("lv2_parry", true, false),
	/** 바위에서 검을 뽑는 발도 컷신 (컷신 시간과 같은 길이) */
	DRAW("draw", false, false),
	/** 진화: 검을 높이 들어 올림 */
	EVOLVE("evolve", true, false),
	/** Lv.1 들고 서 있을 때 어깨에 걸침 (반복, 가장 낮은 우선순위) */
	LV1_CARRY("lv1_carry", false, true),
	/** Lv.1 우클릭: 검을 들여다봄 (툭 치며 시비) */
	LV1_POKE("lv1_poke", true, false),
	// ── 0.2.0: Lv.3 · Lv.4
	/** Lv.3 대시 참격: 몸을 낮춰 검을 뒤로 끌고 돌진, 끝에서 벤다 */
	LV3_DASH("lv3_dash", true, false),
	/** 극딜 궁극기 시작: 검을 비껴 들고 몸을 웅크림 (이후 베기마다 LV2_SLASH 1·2) */
	ULT_FURY("ult_fury", true, false),
	/** 패링 궁극기: 발도 자세로 멈춰 선다 (영역이 유지되는 5초) */
	ULT_TEMPO("ult_tempo", true, false),
	/** 패링 궁극기 마지막 일섬 */
	ULT_TEMPO_FLASH("ult_tempo_flash", true, false),
	/** 흡수 궁극기: 왼손을 뻗어 블랙홀을 붙잡고 검을 치켜듦 */
	ULT_ABSORB("ult_absorb", true, false),
	// ── 0.3.0
	/** 추락 참격: 검을 거꾸로 세워 내리꽂는 자세 */
	PLUNGE("plunge", true, false),
	/** 발도 일섬 */
	IAI("iai", true, false),
	/** Lv.5 혈월 낙인: 검을 하늘의 달로 치켜든다 */
	ULT2_FURY("ult2_fury", true, false),
	/** Lv.5 사건의 지평선: 두 팔을 벌려 공허를 펼친다 */
	ULT2_ABSORB("ult2_absorb", true, false),
	/** 추락 참격 착지: 내리꽂고 한쪽 무릎을 굽힌다 */
	PLUNGE_LAND("plunge_land", true, false);

	/** 애니메이션 이름 (relicblade:{file}) */
	public final String file;
	/** 1인칭에서도 3인칭 팔·검 모델로 보여 줄까 (THIRD_PERSON_MODEL) */
	public final boolean firstPerson;
	/** 반복 모션 (멈출 때까지) */
	public final boolean loop;

	Motion(String file, boolean firstPerson, boolean loop) {
		this.file = file;
		this.firstPerson = firstPerson;
		this.loop = loop;
	}

	public static Motion byId(int id) {
		Motion[] values = values();
		return id >= 0 && id < values.length ? values[id] : NONE;
	}

	/** 공격 모션인가 (공격 키로만 낼 수 있는 것: 서버가 클라이언트 요청을 검사할 때) */
	public boolean isSwing() {
		return switch (this) {
			case LV1_OVERHEAD, LV1_FLAIL, LV1_BACKHAND, LV1_STUMBLE, LV2_SLASH_1, LV2_SLASH_2, LV2_SLASH_3 -> true;
			default -> false;
		};
	}
}
