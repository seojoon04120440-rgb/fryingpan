package kr.telekinesis.power;

/**
 * 모든 수치를 한 곳에. "버거움 → 숙련" 곡선을 여기서 조절한다.
 */
public final class TelekinesisBalance {
	public static final int MAX_LEVEL = 4;

	/** 각 레벨에 도달하는 데 필요한 누적 XP (index 0 = Lv.1). */
	public static final int[] LEVEL_XP = {0, 120, 500, 1500};

	/**
	 * @param flySpeed      원격 도구 최대 비행 속도 (블록/틱)
	 * @param mineSpeed     원격 채굴 속도 배율 (플레이어 직접 채굴 = 1.0)
	 * @param tremble       제어 떨림 세기 (0 = 없음)
	 * @param maxStrain     과부하까지 버티는 틱 수 (-1 = 무제한)
	 * @param overloadTicks 과부하 쿨타임 (틱)
	 * @param range         시선 사거리 (블록)
	 * @param grabPull      부유 끌어당김 강성
	 * @param throwPower    전방 투척 기본 세기 (블록/틱)
	 * @param inertiaGain   시선 휘두름(관성) 배율
	 * @param swingPeriod   채굴 타격 주기 (틱)
	 */
	public record LevelStats(int level, double flySpeed, double mineSpeed, double tremble, int maxStrain,
							 int overloadTicks, double range, double grabPull, double throwPower,
							 double inertiaGain, int swingPeriod) {
		public boolean unlimitedStrain() {
			return maxStrain < 0;
		}

		public double maxThrowSpeed() {
			return 0.8 + throwPower * 0.9;
		}

		/** 염동 검술 베기 주기 (틱). */
		public int attackPeriod() {
			return swingPeriod + 6;
		}

		/** 염동 검술 데미지 배율 (검 공격력 기준). */
		public float swordDamageMul() {
			return switch (level) {
				case 1 -> 0.7f;
				case 2 -> 1.0f;
				case 3 -> 1.2f;
				default -> 1.4f;
			};
		}
	}

	private static final LevelStats[] STATS = {
			// Lv.1 초기 불안정: 느리고 떨리며 금방 과부하
			new LevelStats(1, 0.32, 0.55, 0.11, 300, 160, 14, 0.30, 1.10, 1.4, 10),
			// Lv.2 떨림 사라짐, 속도 대폭 상승
			new LevelStats(2, 0.62, 1.00, 0.00, 900, 110, 22, 0.42, 1.60, 1.9, 8),
			// Lv.3 (다이아 코어와 함께 다이아 도구·몹 포획)
			new LevelStats(3, 0.95, 1.60, 0.00, 2400, 70, 30, 0.52, 2.10, 2.3, 6),
			// Lv.4 (네더라이트 코어와 함께 네더라이트 도구·플레이어 포획)
			new LevelStats(4, 1.30, 2.40, 0.00, -1, 40, 40, 0.62, 2.70, 2.7, 5),
	};

	// ---- XP 보상 ----
	public static final int XP_BLOCK = 1;
	public static final int XP_HARD_BLOCK_BONUS = 1; // 경도 3 이상 (광석 등)
	public static final int XP_THROW = 2;
	public static final int XP_HIT = 3;
	public static final int XP_HIT_CAP_PER_THROW = 3;
	public static final int XP_SWORD_HIT = 2;

	// ---- 쉬프트 + 휠 거리 조절 ----
	public static final double GRAB_DIST_MIN = 1.5;
	public static final double GRAB_DIST_STEP = 0.5;
	public static final double TOOL_REACH_MIN = 2.0;
	public static final double TOOL_REACH_STEP = 1.0;
	/** 검이 알아서 지켜 주는 반경 (시선에 적이 없을 때). */
	public static final double SWORD_GUARD_RADIUS = 7.0;

	// ---- 해금 조건 ----
	public static final Gate DIAMOND_TOOLS = new Gate(CoreTier.DIAMOND, 3, "diamond_tools");
	public static final Gate NETHERITE_TOOLS = new Gate(CoreTier.NETHERITE, 4, "netherite_tools");
	public static final Gate MOB_GRAB = new Gate(CoreTier.DIAMOND, 3, "mob_grab");
	public static final Gate PLAYER_GRAB = new Gate(CoreTier.NETHERITE, 4, "player_grab");

	public record Gate(CoreTier core, int level, String key) {
	}

	// ---- 기타 ----
	/** 행동 직후 짧은 재사용 대기. */
	public static final int ACTION_COOLDOWN = 8;
	/** 실패(거부) 직후 대기. */
	public static final int DENY_COOLDOWN = 12;
	/** 쉬고 있을 때 틱당 과부하 회복량 = base + level. */
	public static final float STRAIN_RECOVERY_BASE = 2.0f;

	private TelekinesisBalance() {
	}

	public static LevelStats stats(int level) {
		int i = Math.max(1, Math.min(MAX_LEVEL, level)) - 1;
		return STATS[i];
	}

	public static int levelForXp(int xp) {
		for (int i = LEVEL_XP.length - 1; i >= 0; i--) {
			if (xp >= LEVEL_XP[i]) return i + 1;
		}
		return 1;
	}

	/** 현재 레벨 안에서의 진행도 0..1 (최대 레벨이면 1). */
	public static float progress(int xp) {
		int lv = levelForXp(xp);
		if (lv >= MAX_LEVEL) return 1f;
		int from = LEVEL_XP[lv - 1];
		int to = LEVEL_XP[lv];
		return Math.max(0f, Math.min(1f, (xp - from) / (float) (to - from)));
	}
}
