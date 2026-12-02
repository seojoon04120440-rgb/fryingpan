package kr.fryingpan;

/** 사슬 고기 갈고리 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class MeatHookConfig {
	// 좌클릭: 사슬 채찍
	public static final float WHIP_DAMAGE = 8.0F;
	public static final int WHIP_INTERVAL = 12;          // 0.6초
	public static final int WHIP_HIT_DELAY = 4;          // 사슬이 뻗는 시간
	public static final int WHIP_SHOWN = 10;             // 손에는 손잡이만 보이는 시간
	public static final double WHIP_RANGE = 4.5;
	public static final double WHIP_ANGLE = 55.0;        // 정면에서 좌우로
	public static final int WHIP_STAGGER = 6;            // 0.3초 경직

	// 패시브: 정육점 표식 (출혈 + 둔화), 채찍으로 다시 때리면 파열
	public static final int MARK_TICKS = CleaverConfig.BLEED_TICKS;
	public static final float RUPTURE_DAMAGE = 7.0F;     // 방어구 무시
	public static final int RUPTURE_SPEED = 60;          // 신속 II 3초

	// 우클릭: 와이어 그랩
	public static final double WIRE_RANGE = 18.0;
	public static final double WIRE_SPEED = 3.0;         // 틱당 날아가는 거리
	public static final float WIRE_DAMAGE = 5.0F;
	public static final int WIRE_COOLDOWN = 80;          // 4초
	public static final int WIRE_MISS_COOLDOWN = 20;     // 헛치면 1초
	public static final double PULL_SPEED = 1.5;
	public static final double PULL_STOP = 1.6;          // 시전자 앞 이 거리까지 끌고 온다
	public static final int PULL_LIMIT = 18;
	public static final int WIRE_STUN = 20;              // 1초
	public static final double REEL_SPEED = 1.7;         // 와이어 이동 속도 (틱당)
	public static final double REEL_STOP = 1.8;
	public static final int REEL_LIMIT = 28;
	public static final int FALL_GRACE = 80;             // 와이어가 끝난 뒤 착지까지 낙하 피해 면역 (최대 4초)

	// F: 공중 낚아채기 → 지면 내리꽂기
	public static final double FINALE_RADIUS = 6.0;
	public static final double FINALE_LAUNCH = 0.72;     // 약 3블록 띄운다
	public static final int FINALE_SLAM = 8;             // 0.4초 뒤 당겨 내림
	public static final double FINALE_SLAM_SPEED = 1.9;
	public static final int FINALE_SLAM_LIMIT = 7;
	public static final float FINALE_DAMAGE = 12.0F;
	public static final float FINALE_PIERCE = 8.0F;      // 방어구 무시
	public static final double FINALE_KNOCKBACK = 0.9;
	public static final int FINALE_STUN_DELAY = 6;
	public static final int FINALE_STUN = 30;
	public static final int FINALE_SLOW = 60;
	public static final int FINALE_COOLDOWN = 440;       // 22초

	// 전용 인챈트 (레벨당 수치)
	public static final float RIP_DAMAGE = 2.0F;         // 뜯어내기 장인
	public static final double LONG_WHIP = 0.5;          // 긴 사슬
	public static final double LONG_WIRE = 3.0;
	public static final int WINCH_COOLDOWN = 10;         // 고속 윈치
	public static final float SLAUGHTER_DAMAGE = 3.0F;   // 도살장 주인
	public static final int SLAUGHTER_COOLDOWN = 40;

	private MeatHookConfig() {
	}
}
