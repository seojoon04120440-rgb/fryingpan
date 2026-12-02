package kr.fryingpan;

/** 와플 아이언의 수치. 20틱 = 1초 */
public interface WaffleConfig {
	int MAX_BATTER = 6;
	int HOLD_TICKS = 160;            // 8초 안에 못 채우면 식기 시작
	int COOL_EVERY = 20;             // 식을 때 1초에 1씩
	int RICH_BATTER = 3;              // 이 양부터 진한 반죽: 화상이 한 겹 더
	// 좌클릭: 와플 아이언 꾹 눌러 굽기 (짧고 묵직한 도구 동작)
	int INTERVAL = 16;
	int HIT_DELAY = 4;
	double RANGE = 2.8;
	double ANGLE = 60.0;
	float DAMAGE = 7.0F;
	double KNOCKBACK = 0.2;
	int STAGGER = 5;
	// 끓는 반죽 화상 (지속 피해, 겹침)
	int GRID_TICKS = 60;
	int GRID_EVERY = 10;
	float GRID_DAMAGE = 1.5F;       // 겹침당
	int MAX_GRID = 3;
	// 우클릭: 반죽 뿌리기
	int SPLASH_COST = 1;
	int SPLASH_COOLDOWN = 24;
	double SPLASH_RANGE = 5.0;
	double SPLASH_RADIUS = 2.6;
	float SPLASH_DAMAGE = 3.0F;
	int POOL_TICKS = 80;
	int POOL_EVERY = 10;
	float POOL_DAMAGE = 2.0F;
	int POOL_SLOW_AMP = 2;
	// F: 와플 압착 프레스
	double PRESS_RANGE = 6.0;
	int PRESS_DELAY = 12;
	double PRESS_RADIUS = 3.6;
	float PRESS_DAMAGE = 12.0F;     // + 반죽 한 와플 아이언당 2
	float PRESS_STEP = 2.0F;
	double PRESS_LIFT = 0.9;
	int PRESS_STUN = 30;
	int PRESS_POOL_TICKS = 120;
	int PRESS_COOLDOWN = 440;       // 22초
	// 인챈트
	float THICK_GRID = 0.4F;        // 진한 와플 육수: 화상 겹침당
	float THICK_POOL = 0.5F;         // 진한 와플 육수: 웅덩이 피해
	int DEEP_BATTER = 2;              // 깊은 와플 아이언: 최대 반죽
	double THROW_RANGE = 2.0;        // 멀리 뿌리기
	double THROW_RADIUS = 0.4;
	float PRESS_BONUS = 3.0F;       // 펄펄 압착 프레스: F 피해
	int PRESS_COOLDOWN_CUT = 40;
}
