package kr.fryingpan;

/** 튀김 바스켓의 수치. 20틱 = 1초. 무기보다는 기름에서 건져 올리고 튀기는 조리 도구 */
public interface BasketConfig {
	int MAX_BATTER = 6;              // 기름 열기 최대
	int HOLD_TICKS = 140;            // 7초 안에 못 올리면 식기 시작
	int COOL_EVERY = 20;             // 식을 때 1초에 1씩
	int RICH_BATTER = 3;             // 이 열기부터 튀김이 두 겹으로 익는다
	// 좌클릭: 건져 올리기 (짧고 위로 퍼 올린다)
	int INTERVAL = 14;
	int HIT_DELAY = 4;
	double RANGE = 2.6;
	double ANGLE = 70.0;
	float DAMAGE = 6.0F;
	double LIFT = 0.42;               // 맞은 적이 위로 떠오른다
	int STAGGER = 4;
	// 튀김 화상 (지속 피해, 겹침)
	int GRID_TICKS = 60;
	int GRID_EVERY = 10;
	float GRID_DAMAGE = 1.0F;       // 겹침당
	int MAX_GRID = 3;
	// 우클릭: 기름 튀기기
	int SPLASH_COST = 1;
	int SPLASH_COOLDOWN = 22;
	double SPLASH_RANGE = 4.5;
	double SPLASH_RADIUS = 2.2;
	float SPLASH_DAMAGE = 3.0F;
	int POOL_TICKS = 80;
	int POOL_EVERY = 10;
	float POOL_DAMAGE = 1.5F;
	int POOL_SLOW_AMP = 1;
	// F: 대형 튀김 건지기 (내 주위를 크게 한 바구니)
	int PRESS_DELAY = 10;
	double PRESS_RADIUS = 4.0;
	float PRESS_DAMAGE = 10.0F;     // + 열기 하나당 2
	float PRESS_STEP = 2.0F;
	double PRESS_LIFT = 1.0;
	int PRESS_STUN = 24;
	int PRESS_POOL_TICKS = 100;
	int PRESS_COOLDOWN = 400;       // 20초
	// 인챈트
	float THICK_GRID = 0.4F;        // 바삭한 튀김: 화상 겹침당
	float THICK_POOL = 0.5F;        // 바삭한 튀김: 웅덩이 피해
	int DEEP_BATTER = 2;            // 큰 바구니: 최대 열기
	double THROW_RANGE = 1.5;       // 튀는 기름
	double THROW_RADIUS = 0.4;
	float PRESS_BONUS = 3.0F;       // 이중 튀김: F 피해
	int PRESS_COOLDOWN_CUT = 40;
}
