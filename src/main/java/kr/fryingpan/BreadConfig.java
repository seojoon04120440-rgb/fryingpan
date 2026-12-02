package kr.fryingpan;

/** 톱니 빵칼의 수치. 20틱 = 1초 */
public interface BreadConfig {
	// 좌클릭: 롱 스윕 슬라이스
	int INTERVAL = 10;
	int HIT_DELAY = 3;
	double RANGE = 4.2;
	double ANGLE = 110.0;
	float DAMAGE = 6.0F;
	float CRIT_MULT = 1.6F;
	// 패시브: 크러스트 파쇄 (외피 파쇄 스택)
	int MAX_CRUST = 5;
	int CRUST_TICKS = 120;
	float CRUST_ARMOR = 1.5F;        // 스택당 방어력 감소
	float CRUST_PIERCE = 0.8F;       // 스택당 추가 관통 절단 피해
	// 톱니 열상 (출혈)
	int BLEED_TICKS = 80;
	int BLEED_EVERY = 10;
	float BLEED_DAMAGE = 0.7F;       // 겹침당
	int MAX_BLEED = 4;
	// 우클릭: 소우-투스 커팅
	int SAW_COOLDOWN = 100;
	int SAW_HITS = 5;
	int SAW_EVERY = 2;
	double SAW_RANGE = 3.4;
	double SAW_ANGLE = 80.0;
	float SAW_DAMAGE = 2.2F;
	double SAW_PUSH = 0.45;          // 앞으로 미끄러지는 속도
	int SAW_STUN = 8;
	// F: 퍼펙트 슬라이싱
	int SLICE_START = 4;
	int SLICE_EVERY = 2;
	int SLICE_COUNT = 12;
	double SLICE_RANGE = 5.0;
	double SLICE_ANGLE = 130.0;
	float SLICE_DAMAGE = 2.4F;
	int FINISH_AT = 32;
	double FINISH_RANGE = 5.6;
	double FINISH_ANGLE = 150.0;
	float FINISH_DAMAGE = 12.0F;
	float FINISH_CUT = 6.0F;         // 방어 무시 마무리 절단
	float FINISH_PER_CRUST = 2.5F;   // 크러스트 스택당 마무리 절단
	double FINISH_KNOCK = 0.9;
	int SLICE_COOLDOWN = 440;        // 22초
	// 인챈트
	float FINE_SERRATION = 0.6F;        // 정교한 톱니: 좌클릭·연속 슬라이스 피해
	float CRUST_BREAKER = 0.4F;      // 크러스트 브레이커: 스택당 관통 절단
	float SAW_MASTER = 0.5F;         // 톱질 달인: 톱질 한 번당 피해
	int SAW_MASTER_CUT = 12;         // 톱질 달인: 재사용 단축(틱)
	float PERFECT_SLICE = 4.0F;      // 퍼펙트 슬라이스: F 마무리 피해
	int PERFECT_COOLDOWN = 40;
}
