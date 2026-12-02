package kr.fryingpan;

/** 만찬의 수확자 수치 모음 */
public interface HarvestConfig {
	// 수확 스택(영혼의 이삭)
	int MAX_STACK = 10;            // 최대 중첩
	int STACK_HOLD = 200;          // 마지막으로 쌓은 뒤 이만큼 지나면 줄기 시작
	int STACK_DECAY = 30;          // 줄기 시작하면 이 간격마다 1씩
	float STACK_POWER = 0.04F;     // 스택 1당 낫 피해 +4%
	double RANGE_PER_STACK = 0.15; // 스택 1당 대참격 사거리 +0.15
	float LEECH = 0.06F;           // 입힌 피해의 6% 를 체력으로 흡수
	float LEECH_PER_STACK = 0.012F;
	float LEECH_CAP = 5.0F;        // 한 번에 흡수하는 최대치

	// 출혈
	int BLEED_TICKS = 100;
	int BLEED_EVERY = 20;
	float BLEED_DAMAGE = 1.4F;

	// 좌클릭: 수확의 대참격
	int INTERVAL = 15;
	int INVERSION_INTERVAL = 9;
	int HIT_DELAY = 4;
	double SWEEP_RANGE = 5.0;
	double SWEEP_ANGLE = 70.0;     // 정면 기준 좌우 각도
	float SWEEP_DAMAGE = 9.0F;
	float SWEEP_PIERCE = 2.0F;

	// 우클릭: 영혼 낫질 회수
	double SPIN_RANGE = 6.4;
	float SPIN_DAMAGE = 4.0F;
	float SPIN_PIERCE = 2.0F;
	int SPIN_COOLDOWN = 110;
	int[] SPIN_PULSES = {3, 9};    // 낫이 돌며 끌어당기는 시점
	double SPIN_PULL = 0.95;
	float SPIN_HEAL = 1.0F;

	// 스킬 1~5 (재사용 틱)
	int[] COOLDOWN = {300, 280, 400, 340, 560};
	// 1 수확의 표식
	double MARK_RANGE = 14.0;
	double MARK_AIM = 9.0;
	double MARK_SPLASH = 4.5;
	int MARK_TICKS = 240;
	float MARK_BOOST = 0.3F;
	// 2 사신의 돌진 베기
	double BLITZ_SPEED = 1.55;
	int BLITZ_TICKS = 6;
	double BLITZ_WIDTH = 2.2;
	float BLITZ_DAMAGE = 7.0F;
	float BLITZ_PIERCE = 5.0F;
	// 3 영혼 수확 파동
	double NOVA_RADIUS = 7.5;
	int NOVA_MIN = 2;
	float NOVA_SPEND = 0.5F;       // 가진 스택의 절반을 해방
	float NOVA_BASE = 6.0F;
	float NOVA_PER_STACK = 2.4F;
	float NOVA_HEAL = 2.0F;        // 맞힌 대상 하나당 회복
	float NOVA_HEAL_CAP = 12.0F;
	// 4 기근의 족쇄
	double FETTER_DISTANCE = 6.0;
	double FETTER_RADIUS = 4.4;
	int FETTER_DELAY = 8;
	int FETTER_STUN = 60;
	int FETTER_SLOW = 120;
	float FETTER_DAMAGE = 7.0F;
	// 5 풍요의 역전
	int INVERSION_TICKS = 200;
	float INVERSION_LEECH = 2.2F;
	double WAVE_LENGTH = 8.0;
	double WAVE_WIDTH = 1.6;
	float WAVE_DAMAGE = 4.0F;

	// F 최후의 추수: 사신 강림
	int FINALE_CHARGE = 30;
	int FINALE_FALL = 14;
	double FINALE_LENGTH = 15.0;
	double FINALE_WIDTH = 7.0;
	float FINALE_DAMAGE = 24.0F;
	float FINALE_PER_STACK = 3.0F;
	float FINALE_PER_BLEED = 1.4F; // 남은 출혈 1회분마다
	float FINALE_HEAL = 0.3F;      // 입힌 피해의 비율만큼 회복
	float FINALE_HEAL_CAP = 24.0F;
	int FINALE_COOLDOWN = 1100;

	// 인챈트
	float EDGE_PER_LEVEL = 0.9F;
	int GRANARY_STACK = 1;
	int GRANARY_HOLD = 40;
	float RAVENOUS_LEECH = 0.02F;
	float GRIM_BONUS = 5.0F;
	int GRIM_CUT = 60;
}
