package kr.fryingpan;

/** 토스터기 유탄발사기 수치. 시간 단위는 틱(20틱 = 1초) */
public final class ToastConfig {
	public static final int SHOT_INTERVAL = 16;
	public static final float SHOT_DAMAGE = 9.0F;
	public static final double SHOT_RADIUS = 2.2;
	public static final double SHOT_KNOCKBACK = 0.9;
	public static final double SHOT_SPEED = 1.0;
	public static final double SHOT_TURN = 0.22;
	public static final float BURN_SECONDS = 3.0F;
	public static final double HOMING_RADIUS = 8.0;
	public static final double AIM_RANGE = 24.0;
	public static final double GRAVITY = 0.04;
	public static final int LIFE = 60;
	public static final int CHARGE_TICKS = 12;
	public static final int CHARGE_MIN = 4;
	public static final int BURST_COOLDOWN = 100;
	public static final float BURST_DAMAGE = 12.0F;
	public static final double BURST_RADIUS = 3.8;
	public static final double BURST_KNOCKBACK = 1.4;
	public static final double BURST_TURN = 0.34;
	public static final double BURST_SPLIT = 18.0;     // 좌우로 갈라지는 각도(도)
	public static final int RESIDUE_TICKS = 40;
	public static final double RESIDUE_RADIUS = 2.2;
	public static final float RESIDUE_DAMAGE = 2.0F;
	public static final int RAIN_COUNT = 12;
	public static final int RAIN_DELAY = 12;           // 0.6초 뒤부터 떨어진다
	public static final int RAIN_GAP = 2;
	public static final float RAIN_DAMAGE = 6.0F;
	public static final double RAIN_AREA = 7.0;
	public static final double RAIN_RADIUS = 2.5;
	public static final double RAIN_HEIGHT = 14.0;
	public static final double RAIN_AIM = 30.0;
	/** 한 번의 유성우에서 같은 대상에게 이 횟수를 넘으면 피해가 줄어든다. */
	public static final int RAIN_FULL_HITS = 5;
	public static final float RAIN_EXTRA = 0.4F;
	public static final int RAIN_COOLDOWN = 400;
	public static final float TOAST_DROP_CHANCE = 0.35F;
	public static final float HOT_DAMAGE = 2.0F;       // 고화력 열선
	public static final double GUIDE_RADIUS = 2.0;     // 정밀 유도
	public static final double GUIDE_TURN = 0.06;
	public static final double LOAF_RADIUS = 0.35;     // 대용량 식빵
	public static final int POP_INTERVAL = 2;          // 빠른 팝업
	public static final int POP_COOLDOWN = 40;

	private ToastConfig() {
	}
}
