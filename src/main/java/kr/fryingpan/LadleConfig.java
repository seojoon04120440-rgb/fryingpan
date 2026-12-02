package kr.fryingpan;

/** 사골 국자의 수치. 20틱 = 1초 */
public interface LadleConfig {
	int MAX_BROTH = 6;
	int HOLD_TICKS = 160;            // 8초 안에 못 채우면 식기 시작
	int COOL_EVERY = 20;             // 식을 때 1초에 1씩
	int RICH_BROTH = 3;              // 이 양부터 진한 국물: 화상이 한 겹 더
	// 좌클릭: 국자 후려치기 (길고 좁다)
	int INTERVAL = 12;
	int HIT_DELAY = 4;
	double RANGE = 4.4;
	double ANGLE = 45.0;
	float DAMAGE = 9.0F;
	double KNOCKBACK = 0.4;
	int STAGGER = 5;
	// 끓는 국물 화상 (지속 피해, 겹침)
	int SCALD_TICKS = 60;
	int SCALD_EVERY = 10;
	float SCALD_DAMAGE = 1.0F;       // 겹침당
	int MAX_SCALD = 3;
	// 우클릭: 국물 뿌리기
	int SPLASH_COST = 1;
	int SPLASH_COOLDOWN = 24;
	double SPLASH_RANGE = 8.0;
	double SPLASH_RADIUS = 2.6;
	float SPLASH_DAMAGE = 5.0F;
	int POOL_TICKS = 80;
	int POOL_EVERY = 10;
	float POOL_DAMAGE = 1.5F;
	int POOL_SLOW_AMP = 1;
	// F: 사골 간헐천
	double GEYSER_RANGE = 10.0;
	int GEYSER_DELAY = 12;
	double GEYSER_RADIUS = 4.2;
	float GEYSER_DAMAGE = 12.0F;     // + 국물 한 국자당 2
	float GEYSER_STEP = 2.0F;
	double GEYSER_LIFT = 0.9;
	int GEYSER_STUN = 15;
	int GEYSER_POOL_TICKS = 120;
	int GEYSER_COOLDOWN = 460;       // 23초
	// 인챈트
	float THICK_SCALD = 0.4F;        // 진한 사골 육수: 화상 겹침당
	float THICK_POOL = 0.5F;         // 진한 사골 육수: 웅덩이 피해
	int DEEP_BROTH = 2;              // 깊은 국자: 최대 국물
	double THROW_RANGE = 2.0;        // 멀리 뿌리기
	double THROW_RADIUS = 0.4;
	float GEYSER_BONUS = 3.0F;       // 펄펄 간헐천: F 피해
	int GEYSER_COOLDOWN_CUT = 40;
}
