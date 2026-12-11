package kr.telekinesis.power;

/**
 * 모든 수치를 한 곳에. 성능은 차고 있는 브레이슬릿의 코어 등급으로만 정해진다.
 */
public final class TelekinesisBalance {
	/**
	 * @param tier        코어 등급 단계 (1 자수정 / 2 다이아 / 3 네더라이트)
	 * @param flySpeed    원격 도구 최대 비행 속도 (블록/틱)
	 * @param mineSpeed   원격 채굴 속도 배율 (플레이어 직접 채굴 = 1.0)
	 * @param range       시선 사거리 (블록)
	 * @param grabPull    부유 끌어당김 강성
	 * @param throwPower  전방 투척 기본 세기 (블록/틱)
	 * @param inertiaGain 시선 휘두름(관성) 배율
	 * @param swingPeriod 채굴 타격 주기 (틱)
	 * @param swordDamage 염동 검술 데미지 배율 (검 공격력 기준)
	 */
	public record PowerStats(int tier, double flySpeed, double mineSpeed, double range, double grabPull,
							 double throwPower, double inertiaGain, int swingPeriod, float swordDamage) {
		public double maxThrowSpeed() {
			return 0.8 + throwPower * 0.9;
		}

		/** 염동 검술 베기 주기 (틱). */
		public int attackPeriod() {
			return swingPeriod + 6;
		}

		/** 비행 반응성 (클수록 시선에 착 붙는다). */
		public double response() {
			return 0.4 + 0.12 * tier;
		}

		/** 붙잡을 때 기본 거리 상한. */
		public double maxInitialHold() {
			return 4.5 + tier * 1.2;
		}
	}

	private static final PowerStats[] STATS = {
			new PowerStats(1, 0.62, 1.00, 22, 0.42, 1.60, 1.9, 8, 1.0f), // 자수정
			new PowerStats(2, 0.95, 1.60, 30, 0.52, 2.10, 2.3, 6, 1.2f), // 다이아
			new PowerStats(3, 1.30, 2.40, 40, 0.62, 2.70, 2.7, 5, 1.4f), // 네더라이트
	};

	public static PowerStats stats(CoreTier core) {
		return STATS[core.ordinal()];
	}

	/** 클라이언트 렌더러용 (엔티티에 동기화된 단계 번호). */
	public static PowerStats byTier(int tier) {
		return STATS[Math.max(1, Math.min(STATS.length, tier)) - 1];
	}

	// ---- 쉬프트 + 휠 거리 조절 ----
	public static final double GRAB_DIST_MIN = 1.5;
	public static final double GRAB_DIST_STEP = 0.5;
	public static final double TOOL_REACH_MIN = 2.0;
	public static final double TOOL_REACH_STEP = 1.0;
	/** 검이 알아서 지켜 주는 반경 (시선에 적이 없을 때). */
	public static final double SWORD_GUARD_RADIUS = 7.0;
	/** 염동 검 휩쓸기 범위 (대상 주변, 블록). */
	public static final double SWORD_SWEEP_RADIUS = 1.75;
	/** 곡괭이와 함께 띄웠을 때 왼쪽 호위 검의 반경. */
	public static final double SWORD_ESCORT_RADIUS = 8.0;

	// ---- 해금 조건 (코어 등급) ----
	public static final Gate DIAMOND_TOOLS = new Gate(CoreTier.DIAMOND, "diamond_tools");
	public static final Gate NETHERITE_TOOLS = new Gate(CoreTier.NETHERITE, "netherite_tools");
	public static final Gate MOB_GRAB = new Gate(CoreTier.DIAMOND, "mob_grab");
	public static final Gate PLAYER_GRAB = new Gate(CoreTier.NETHERITE, "player_grab");

	public record Gate(CoreTier core, String key) {
	}

	// ---- 기타 ----
	/** 행동 직후 짧은 재사용 대기. */
	public static final int ACTION_COOLDOWN = 8;
	/** 실패(거부) 직후 대기. */
	public static final int DENY_COOLDOWN = 12;

	private TelekinesisBalance() {
	}
}
