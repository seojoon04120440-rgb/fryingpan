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
