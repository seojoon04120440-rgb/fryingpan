package kr.relic.blade;

/**
 * 수치 한 곳 모음. 밸런스는 여기와 {@link BladeStage} 표만 바꾸면 된다.
 * 시간은 모두 틱 (20틱 = 1초).
 */
public final class BladeConfig {
	private BladeConfig() {
	}

	// ── 전투 데이터(XP)
	/** 적중 1회 */
	public static final int XP_HIT = 2;
	/** 치명타 추가 */
	public static final int XP_CRIT_BONUS = 3;
	/** 처치 1회 (적대적 몹은 1.5배) */
	public static final int XP_KILL = 12;
	/** 검을 든 채 맞기 (맞으면서 배운다) */
	public static final int XP_HURT = 1;
	/** 패링 성공 / 완벽 패링 */
	public static final int XP_PARRY = 6;
	public static final int XP_PERFECT_PARRY = 10;
	/** 검기로 맞힌 대상 하나 */
	public static final int XP_WAVE_HIT = 2;

	// ── 막 휘두르기 (Lv.1)
	/** 공격 게이지가 이보다 덜 찼는데 휘두르면 '무지성 난타'로 기록 */
	public static final float MASH_THRESHOLD = 0.6F;
	/** 막 휘두르기 넉백 흔들림 (0.4 ~ 0.4+이 값) */
	public static final float CRUDE_KNOCKBACK_SPREAD = 0.55F;
	/** 헛스윙이 이만큼 이어지면 대사 */
	public static final int WHIFF_STREAK = 3;
	/** 이 시간 안에 이어진 스윙만 연속으로 센다 */
	public static final int STREAK_WINDOW = 50;

	// ── 패링 (Lv.2)
	/** 우클릭 후 이 틱 안에 들어온 공격은 완벽 패링 (피해 0 + 반격) */
	public static final int PERFECT_PARRY_TICKS = 6;
	/** 이 틱까지는 일반 패링 (피해 0) */
	public static final int PARRY_TICKS = 12;
	/** 패링 창이 지난 뒤 다시 패링할 수 있을 때까지 */
	public static final int PARRY_COOLDOWN = 16;
	/** 완벽 패링 반격 피해와 경직 */
	public static final float PARRY_COUNTER_DAMAGE = 4.0F;
	public static final int PARRY_STUN_TICKS = 20;

	// ── 3타째 검기 (Lv.2)
	/** 이 틱 안에 이어 맞혀야 콤보가 이어진다 */
	public static final int COMBO_WINDOW = 30;
	public static final float WAVE_RANGE = 5.5F;
	public static final float WAVE_RADIUS = 1.1F;
	public static final float WAVE_DAMAGE = 4.0F;

	// ── 대시 참격 (Lv.3+, 웅크리고 우클릭)
	public static final int DASH_TICKS = 6;
	/** 한 틱에 나아가는 속도 (블록/틱) → 약 7블록 */
	public static final double DASH_SPEED = 1.25;
	public static final float DASH_DAMAGE = 8.0F;
	public static final float DASH_HIT_RADIUS = 1.4F;
	public static final int DASH_COOLDOWN = 80;
	/** 패링·기동 분기는 대시 재사용이 절반 */
	public static final int DASH_COOLDOWN_TEMPO = 40;

	// ── 에너지 파동 (Lv.3+, 난타가 아닌 적중마다)
	/** 맞은 대상에게 방어구 무시 추가 피해 */
	public static final float PULSE_DAMAGE = 2.5F;
	/** 대상 둘레의 다른 적에게 */
	public static final float PULSE_SPLASH = 1.5F;
	public static final float PULSE_RADIUS = 2.2F;

	// ── 궁극기 (Lv.4, 기본 X 키)
	public static final int ULT_COOLDOWN = 20 * 30;
	/** 극딜·돌진: 적혈 난무 - 적 사이를 순간이동하며 벤다 */
	public static final int FURY_HITS = 6;
	public static final int FURY_INTERVAL = 5;
	public static final float FURY_HIT_DAMAGE = 9.0F;
	public static final float FURY_FINISH_DAMAGE = 14.0F;
	public static final float FURY_RANGE = 12.0F;
	public static final float FURY_FINISH_RADIUS = 4.5F;
	/** 패링·기동: 정적의 영역 - 둘레 적을 거의 멈추고, 모든 공격을 자동으로 받아치다 마지막에 일섬 */
	public static final int TEMPO_TICKS = 100;
	public static final float TEMPO_RADIUS = 9.0F;
	public static final float TEMPO_FLASH_DAMAGE = 8.0F;
	public static final float TEMPO_FLASH_PER_COUNTER = 3.0F;
	/** 속성 흡수: 공허 포식 - 조준한 곳에 블랙홀, 끌어당기다 붕괴 */
	public static final int ABSORB_TICKS = 60;
	public static final float ABSORB_RANGE = 18.0F;
	public static final float ABSORB_RADIUS = 7.0F;
	public static final float ABSORB_TICK_DAMAGE = 2.0F;
	public static final float ABSORB_FINISH_DAMAGE = 10.0F;
	/** 충전 1당 붕괴 추가 피해 */
	public static final float ABSORB_PER_CHARGE = 0.2F;
	public static final int MAX_CHARGE = 100;

	// ── Lv.4 분기 패시브
	/** 극딜: 처치하면 힘 I 이 시간만큼 */
	public static final int FURY_KILL_STRENGTH = 80;
	/** 패링: 패링 창이 이 배수만큼 길다 */
	public static final int TEMPO_PARRY_MULTIPLIER = 2;
	/** 흡수: 파동이 맞힐 때마다 체력 회복 */
	public static final float ABSORB_LIFESTEAL = 1.0F;

	// ── 0.3.0 새 기술
	/** 추락 참격: 공중에서 웅크리면 내리꽂힌다 (이만큼 떨어지고 있을 때부터) */
	public static final float PLUNGE_MIN_FALL = 2.5F;
	public static final float PLUNGE_RADIUS = 3.5F;
	public static final float PLUNGE_BASE = 4.0F;
	public static final float PLUNGE_PER_BLOCK = 1.2F;
	public static final float PLUNGE_MAX = 18.0F;
	public static final int PLUNGE_COOLDOWN = 40;
	/** 발도 일섬: 우클릭을 이만큼 누르고 있다가 떼면 */
	public static final int IAI_CHARGE = 30;
	public static final float IAI_RANGE = 8.0F;
	public static final float IAI_DAMAGE = 9.0F;
	/** 단계당 추가 */
	public static final float IAI_PER_LEVEL = 1.5F;
	public static final int IAI_COOLDOWN = 60;
	/** 패링 성공 뒤 이 틱 안에 치면 반격 일격 */
	public static final int COUNTER_WINDOW = 25;
	public static final float COUNTER_DAMAGE = 5.0F;
	/** 대시 직후 이 틱 안에 치면 연계 베기 (대상 둘레) */
	public static final int DASH_LINK_WINDOW = 15;
	public static final float DASH_LINK_DAMAGE = 5.0F;

	// ── Lv.5 두 번째 궁극기 (웅크리고 X)
	public static final int ULT2_COOLDOWN = 20 * 45;
	/** 혈월 낙인: 16블록 안 적에 낙인 → 1.5초 뒤 거대한 초승달이 모두를 벤다, 체력 30% 이하는 처형 */
	public static final float MOON_RANGE = 16.0F;
	public static final float MOON_DAMAGE = 14.0F;
	public static final float MOON_EXECUTE = 0.3F;
	/** 무명일섬: 14블록 안 적 최대 8을 멈춘 시간 속에서 지나치며 벤 뒤 한꺼번에 */
	public static final float NAMELESS_RANGE = 14.0F;
	public static final int NAMELESS_TARGETS = 8;
	public static final float NAMELESS_DAMAGE = 16.0F;
	/** 사건의 지평선: 8초 동안 둘레 6블록 흡수 → 해방 */
	public static final int HORIZON_TICKS = 160;
	public static final float HORIZON_RADIUS = 6.0F;
	public static final float HORIZON_DRAIN = 1.5F;
	public static final float HORIZON_BURST = 8.0F;

	// ── 대사
	/** 어떤 대사든 한 번 나온 뒤 다음 대사까지 최소 간격 (우선순위가 높은 대사는 무시) */
	public static final int DIALOGUE_GLOBAL_GAP = 50;
	/** 들고만 있고 싸우지 않으면 '심심함' 대사 */
	public static final int IDLE_TICKS = 20 * 90;
	/** 체력이 이 비율 아래로 떨어지면 위험 대사 */
	public static final float LOW_HEALTH = 0.3F;

	// ── 진화 연출
	public static final int EVOLVE_LENGTH = 70;
	/** 이 틱에 단계가 실제로 바뀐다 (모델 교체 순간) */
	public static final int EVOLVE_SWAP = 46;
}
