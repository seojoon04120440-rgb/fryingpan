package kr.fryingpan;

/** 정육용 전동 전기톱 수치 (시간은 틱, 20틱 = 1초) */
public final class ChainsawConfig {
	// 패시브: 모터 RPM
	public static final int MAX_STACKS = 8;
	public static final int STACK_TICKS = 80;            // 4초 안에 다시 못 맞히면 식는다
	public static final float STACK_PIERCE = 0.3F;       // 1중첩당 방어구 무시 절단 피해
	public static final int HOT_STACKS = 4;              // 이 중첩부터 터보: 출혈이 하나 더 쌓인다
	public static final int ARMOR_STACKS = 3;            // 이 중첩부터 맞은 적의 방어력이 깎인다
	public static final int ARMOR_AMOUNT = 1;
	public static final int ARMOR_TICKS = 60;

	// 좌클릭: 헤비 슬래시
	public static final int INTERVAL = 14;               // 0.7초
	public static final int STACKS_PER_STEP = 3;         // 3중첩마다 간격 -1틱 (8중첩 0.6초)
	public static final int HIT_DELAY = 4;
	public static final double RANGE = 4.0;
	public static final double ANGLE = 60.0;
	public static final float DAMAGE = 11.0F;
	public static final double KNOCKBACK = 0.45;
	public static final int STAGGER = 6;                 // 0.3초
	public static final int STAGGER_EVERY = 30;          // 같은 적은 1.5초에 한 번만 경직

	// 우클릭 꾹: 풀 스로틀 그라인드
	public static final int GRIND_INTERVAL = 3;
	public static final double GRIND_RANGE = 3.2;
	public static final double GRIND_ANGLE = 35.0;
	public static final float GRIND_DAMAGE = 2.5F;
	public static final double GRIND_PUSH = 0.14;        // 맞는 동안 천천히 밀려난다
	public static final int GRIND_SLOW_TICKS = 10;       // 맞은 적의 이동 둔화 (구속 III)
	public static final int GRIND_BLEED_EVERY = 3;       // 세 번 갈 때마다 출혈 하나
	public static final int GRIND_STACK_EVERY = 2;       // 두 번 갈 때마다 RPM 하나
	public static final int GRIND_STAGGER = 4;
	public static final int SELF_SLOW_TICKS = 8;         // 갈고 있는 동안 내 걸음도 무거워진다 (구속 I)

	// F: 오버드라이브 리퍼
	public static final int REV_TICKS = 8;               // 모터를 끝까지 돌린다
	public static final int DASH_TICKS = 14;
	public static final double DASH_SPEED = 0.85;        // 틱당 거리 (모두 12블록 안팎)
	public static final double DASH_WIDTH = 1.5;
	public static final double DASH_AHEAD = 1.6;
	public static final int DASH_INTERVAL = 2;
	public static final float DASH_DAMAGE = 3.0F;        // 방어구 무시
	public static final float DASH_STACK = 0.15F;        // 1중첩당
	public static final int DASH_STAGGER = 3;
	public static final int FINISH_DELAY = 5;            // 돌진이 끝나고 올려 베기까지
	public static final double FINISH_RANGE = 4.8;
	public static final double FINISH_ANGLE = 70.0;
	public static final float FINISH_DAMAGE = 24.0F;
	public static final float FINISH_BLEED_BURST = 2.5F; // 쌓인 출혈 하나당 폭발 피해 (출혈은 사라진다)
	public static final double FINISH_KNOCKBACK = 0.7;
	public static final double FINISH_LIFT = 0.95;       // 공중으로 띄우는 속도
	public static final int FINISH_BLEED = 2;
	public static final int REAPER_COOLDOWN = 440;       // 22초

	// 전용 인챈트 (레벨당)
	public static final float RAZOR_PIERCE = 0.12F;      // 면도날 체인: RPM 중첩당 절단 피해
	public static final int OVERHEAT_STACKS = 2;         // 과열 모터: 최대 RPM
	public static final int OVERHEAT_TICKS = 20;         // 과열 모터: RPM 유지
	public static final int LACERATION_BLEED = 1;        // 깊은 열상: 슬래시·리퍼가 더 쌓는 출혈
	public static final float REAPER_DAMAGE = 4.0F;      // 리퍼 장인: 마무리 피해
	public static final int REAPER_COOLDOWN_CUT = 30;    // 리퍼 장인: F 재사용

	private ChainsawConfig() {
	}
}
