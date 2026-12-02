package kr.fryingpan;

/** 셰프 카빙 나이프 & 연마봉의 수치. 20틱 = 1초 */
public interface CarverConfig {
	// 좌클릭: 교차 카빙 연격 (한 번에 두 번, 십자로 벤다)
	int INTERVAL = 12;               // 예리함이 쌓이면 빨라진다.
	int MIN_INTERVAL = 6;
	int FIRST_DELAY = 3;
	int SECOND_DELAY = 7;
	double RANGE = 3.0;
	double ANGLE = 80.0;
	float DAMAGE = 3.5F;             // 베기 한 번
	// 패시브: 예리한 결 썰기
	int MAX_EDGE = 5;
	int EDGE_HOLD = 70;              // 3.5초 안에 못 이으면 한 칸씩 사라진다.
	float EDGE_PIERCE = 0.6F;        // 예리함 한 칸당 방어구 무시 피해
	// 연마 각성
	int HONE_COOLDOWN = 260;
	int HONE_TICKS = 160;
	int HONE_CRITS = 4;              // 확정 치명타 베기 횟수
	float CRIT_MULT = 1.5F;
	float HONE_DAMAGE_MULT = 1.15F;
	double HONE_REACH = 0.8;         // 연마 중 베기 범위
	float HONE_CUT = 1.0F;           // 연마 중 추가 절단 피해
	int HONE_STRENGTH_AMP = 0;
	int HONE_HASTE_AMP = 1;
	int HONE_SPEED_AMP = 0;
	// 출혈
	int BLEED_TICKS = 80;
	int BLEED_EVERY = 10;
	float BLEED_DAMAGE = 0.8F;       // 겹침당
	int MAX_BLEED = 4;
	// F: 달인의 난도질
	int DASH_TICKS = 4;
	double DASH_SPEED = 0.6;
	int FLURRY_START = 6;
	int FLURRY_EVERY = 2;
	int FLURRY_SLASHES = 10;
	double FLURRY_RANGE = 3.8;
	float FLURRY_DAMAGE = 2.5F;
	int FINISH_AT = 30;
	double FINISH_RANGE = 4.8;
	float FINISH_DAMAGE = 14.0F;
	float BURST_PER_BLEED = 2.5F;    // 출혈 한 겹당 터지는 피해
	int FINISH_STUN = 16;
	int FLURRY_COOLDOWN = 440;       // 22초
	// 인챈트
	float KEEN_GRAIN = 0.5F;         // 날카로운 결: 베기당 피해
	int FINE_HONE_TICKS = 40;        // 정밀 연마: 연마 시간
	float BLEED_EDGE = 0.4F;         // 피 맛 칼날: 출혈 겹침당 피해
	float MASTER_FINISH = 4.0F;      // 달인의 마무리: F 마무리 피해
	int MASTER_COOLDOWN_CUT = 40;
}
