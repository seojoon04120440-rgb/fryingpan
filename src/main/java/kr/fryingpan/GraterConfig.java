package kr.fryingpan;

/** 치즈 그레이터 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class GraterConfig {
	// 좌클릭: 강판 후려치기. (방어구에 깎이는 타격 + 방어구를 무시하는 긁힘)
	public static final float SWING_DAMAGE = 8.0F;
	public static final float SCRAPE_DAMAGE = 3.0F;
	public static final int SWING_INTERVAL = 13;         // 0.65초
	public static final int SWING_HIT_DELAY = 3;         // 내려치는 순간
	public static final double SWING_RANGE = 3.8;
	public static final double SWING_ANGLE = 50.0;       // 정면에서 좌우로
	public static final int SWING_SLOW = 40;             // 둔화 I 2초

	// 우클릭: 강판 방패
	public static final float GUARD_TAKEN = 0.25F;       // 정면 피해 75% 감소
	public static final double DEFLECT_REACH = 2.6;
	public static final double DEFLECT_SPEED = 0.6;
	public static final float REFLECT_DAMAGE = 5.0F;     // 방어구 무시
	public static final int REFLECT_BLEED = 2;           // 출혈 중첩
	public static final int REFLECT_STUN = 12;           // 짧은 경직
	public static final int REFLECT_GAP = 10;            // 같은 상대에게 다시 반사하기까지

	// 방패 자세 + 좌클릭: 실드 배시
	public static final double BASH_RANGE = 4.0;
	public static final float BASH_DAMAGE = 8.0F;
	public static final double BASH_KNOCKBACK = 1.6;
	public static final int BASH_STUN_DELAY = 6;         // 밀려난 다음에 기절한다
	public static final int BASH_STUN = 25;
	public static final int BASH_SLOW = 70;
	public static final int BASH_COOLDOWN = 100;         // 5초

	// F: 파마산 블리자드
	public static final int BLIZZARD_WINDUP = 10;        // 강판을 세우는 시간
	public static final int BLIZZARD_TICKS = 100;        // 5초
	public static final double BLIZZARD_RANGE = 8.0;
	public static final double BLIZZARD_ANGLE = 35.0;
	public static final int BLIZZARD_HIT_INTERVAL = 5;   // 초당 4번
	public static final float BLIZZARD_DAMAGE = 1.0F;    // 방어구·보호 인챈트 무시
	public static final int BLIZZARD_BLEED_INTERVAL = 20;
	public static final int BLIZZARD_SLOW_LEVEL = 6;     // 둔화 VII: 제자리
	public static final int BLIZZARD_SLOW = 30;
	public static final int BLIZZARD_BLIND = 40;
	public static final int BLIZZARD_FREEZE = 6;         // 틱마다 쌓이는 동상
	public static final int BLIZZARD_COOLDOWN = 480;     // 24초
	public static final float BLIZZARD_PROP_SIZE = 2.2F;

	// 전용 인챈트 (레벨당 수치)
	public static final float FINE_SCRAPE = 1.0F;        // 촘촘한 칼날
	public static final float FINE_BLIZZARD = 0.25F;
	public static final float SPIKE_REFLECT = 2.0F;      // 가시 방패
	public static final double CHARGE_RANGE = 1.0;       // 불도저
	public static final int CHARGE_COOLDOWN = 20;
	public static final double AGED_RANGE = 1.0;         // 숙성 파마산
	public static final int AGED_COOLDOWN = 40;

	private GraterConfig() {
	}
}
