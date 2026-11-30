package kr.fryingpan;

/** 주방 집게 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class TongsConfig {
	// 좌클릭: 콱! 집기
	public static final double ATTACK_DAMAGE = 12.0;
	public static final double ATTACK_SPEED = 1.4;
	public static final int STUN_TICKS = 6;            // 0.3초 경직
	public static final int CLOSE_LINGER = 5;          // 때린 뒤 오므리고 있는 시간

	// 우클릭: 뒤집기
	public static final double FLIP_RANGE = 3.5;
	public static final float FLIP_DAMAGE = 10.0F;
	public static final double FLIP_UP = 0.95;
	public static final double FLIP_BACK = 0.45;
	public static final float FLIP_BURN_SECONDS = 2.0F;
	public static final int FLIP_COOLDOWN = 100;       // 5초

	// 웰던: 이미 불붙은 대상을 뒤집거나 던지면 터진다
	public static final float WELL_DONE_DAMAGE = 14.0F;
	public static final float WELL_DONE_SPLASH = 6.0F;
	public static final double WELL_DONE_RADIUS = 2.5;

	// F: 포획
	public static final double GRAB_RANGE = 3.0;
	public static final double GRAB_DISTANCE = 1.8;    // 시선 앞 이 거리에 매달린다
	public static final int GRAB_TICKS = 100;          // 최대 5초
	public static final int GRAB_COOLDOWN = 200;       // 놓은 뒤 10초
	public static final float SLAM_DAMAGE = 18.0F;
	public static final float THROW_DAMAGE = 10.0F;
	public static final double THROW_SPEED = 1.7;

	// 탈출 (잡힌 플레이어)
	public static final float STRUGGLE_GAIN = 7.0F;    // 한 번 누를 때 (100 이면 탈출)
	public static final float STRUGGLE_DECAY = 0.4F;   // 틱마다 줄어드는 양
	public static final int STRUGGLE_INTERVAL = 2;     // 이보다 빠른 입력은 무시 (매크로 방지)
	public static final double ESCAPE_PUSH = 0.9;      // 탈출하면 뒤로 밀려난다
	public static final int IMMUNE_TICKS = 60;         // 풀려난 뒤 3초는 다시 못 잡음

	// 전용 인챈트 (레벨당 수치)
	public static final float GRIP_RESIST = 1.0F;      // 단단한 손아귀: 탈출 게이지가 덜 참
	public static final int GRIP_TICKS = 10;
	public static final double LONG_REACH = 0.75;      // 긴 집게
	public static final float MASTER_DAMAGE = 3.0F;    // 웰던 마스터
	public static final double MASTER_RADIUS = 0.5;
	public static final double POWER_SPEED = 0.3;      // 강속구
	public static final float POWER_DAMAGE = 3.0F;

	private TongsConfig() {
	}
}
