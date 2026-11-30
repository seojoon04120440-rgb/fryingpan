package kr.fryingpan;

/** 육망치 수치. 시간 단위는 틱(20틱 = 1초) */
public final class HammerConfig {
	public static final double ATTACK_DAMAGE = 11.0;
	public static final double ATTACK_SPEED = 1.4;
	// 연육 (방어구 파쇄)
	public static final int MAX_STACKS = 4;
	public static final int STACK_TICKS = 120;
	public static final double ARMOR_PER_STACK = 0.15;
	public static final float DAMAGE_PER_STACK = 0.08F;
	public static final float TRUE_DAMAGE = 4.0F;
	// 2타
	public static final int COMBO_WINDOW = 30;
	public static final int STAGGER_TICKS = 12;
	// 우클릭 지진 스매시
	public static final int CHARGE_TICKS = 10;
	public static final int QUAKE_DELAY = 3;
	public static final float QUAKE_DAMAGE = 13.0F;
	public static final double QUAKE_LINE = 5.0;
	public static final double QUAKE_HALF_WIDTH = 1.4;
	public static final double QUAKE_RADIUS = 3.0;
	public static final double QUAKE_LAUNCH = 0.8;
	public static final int QUAKE_COOLDOWN = 120;
	public static final int GUARD_BREAK_TICKS = 100;
	// F: 100톤 다짐 러시
	public static final int RUSH_START = 6;
	public static final int RUSH_GAP = 2;
	public static final int RUSH_HITS = 12;
	public static final int RUSH_FINISH = 36;
	public static final float RUSH_DAMAGE = 2.0F;
	public static final double RUSH_RANGE = 4.5;
	public static final double RUSH_ANGLE = 70.0;
	public static final float FINISH_DAMAGE = 18.0F;
	public static final double FINISH_RADIUS = 6.0;
	public static final int RUSH_COOLDOWN = 400;
	// 인챈트 (레벨당)
	public static final float HEAVY_DAMAGE = 2.0F;
	public static final float MASTER_DAMAGE = 1.0F;
	public static final int MASTER_TICKS = 40;
	public static final double EARTHQUAKE_LINE = 1.0;
	public static final double EARTHQUAKE_RADIUS = 0.5;
	public static final float MINCE_DAMAGE = 0.5F;
	public static final int MINCE_COOLDOWN = 50;

	private HammerConfig() {
	}
}
