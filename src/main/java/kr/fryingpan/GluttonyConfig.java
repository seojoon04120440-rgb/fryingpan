package kr.fryingpan;

/** 포식의 은식기 세트 수치 모음 */
public interface GluttonyConfig {
	int UTENSILS = 6;           // 부유 은식기 수
	int RECALL_TICKS = 50;      // 사출한 은식기가 돌아오는 시간
	int MAX_STACK = 10;         // 포식 스택 최대
	int STACK_HOLD = 140;       // 스택이 줄기 시작하기까지
	int STACK_DECAY = 24;       // 이후 스택 1이 줄어드는 간격
	double STACK_DAMAGE = 0.04; // 스택 1당 피해 증가
	float STACK_HEAL = 0.35F;   // 맞힐 때 회복량(스택 1당 가산)
	float BASE_HEAL = 0.3F;
	int FULL_STACK_STAB = 4;    // 가득 찬 스택일 때 추가 관통 피해

	// 좌클릭: 은빛 만찬의 칼날
	int INTERVAL = 9;
	int HIT_DELAY = 2;
	double KNIFE_RANGE = 18.0;
	float KNIFE_DAMAGE = 6.5F;
	float KNIFE_PIERCE = 2.0F;
	double POKE_RANGE = 3.4;    // 식기가 모두 나가 있을 때의 근접 찌르기
	float POKE_DAMAGE = 4.5F;

	// 우클릭: 만찬의 포크 결박
	double FORK_RANGE = 14.0;
	float FORK_DAMAGE = 5.5F;
	int FORK_BIND = 50;
	int FORK_COOLDOWN = 36;
	double FORK_KNOCK = 1.1;

	// 스킬 1~5, 궁극
	int[] COOLDOWN = {360, 300, 420, 340, 400};
	// 1 원탁의 장벽
	int AEGIS_TICKS = 100;
	double AEGIS_RADIUS = 3.4;
	float AEGIS_DAMAGE = 2.5F;
	int AEGIS_EVERY = 5;
	// 2 일제 사격
	double BARRAGE_RANGE = 16.0;
	float BARRAGE_DAMAGE = 4.5F;
	float BARRAGE_PIERCE = 2.5F;
	int BARRAGE_BLEED = 3;
	// 3 소용돌이
	double VORTEX_DISTANCE = 6.5;
	double VORTEX_RADIUS = 5.0;
	int VORTEX_TICKS = 70;
	int VORTEX_EVERY = 10;
	float VORTEX_DAMAGE = 4.0F;
	// 4 사형 선고
	double GUILLOTINE_RANGE = 16.0;
	int GUILLOTINE_DELAY = 18;
	double GUILLOTINE_RADIUS = 3.2;
	float GUILLOTINE_DAMAGE = 17.0F;
	int GUILLOTINE_STUN = 40;
	// 5 회수
	double DEVOUR_RANGE = 12.0;
	double DEVOUR_WIDTH = 2.2;
	float DEVOUR_DAMAGE = 7.0F;
	float DEVOUR_HEAL = 1.0F;
	float DEVOUR_HEAL_PER_STACK = 0.9F;
	int DEVOUR_STACKS = 6;
	// 출혈
	int BLEED_TICKS = 80;
	int BLEED_EVERY = 10;
	float BLEED_DAMAGE = 0.8F;
	int MAX_BLEED = 5;
	// F 심연의 최후 만찬
	int FEAST_CHARGE = 26;
	double FEAST_LENGTH = 15.0;
	double FEAST_WIDTH = 3.4;
	float FEAST_WAVE = 7.0F;
	float FEAST_FINAL = 24.0F;
	double FEAST_RADIUS = 6.5;
	float FEAST_HEAL = 0.18F;   // 준 피해의 일부
	float FEAST_HEAL_CAP = 14.0F;
	int FEAST_COOLDOWN = 700;
	// 인챈트
	float EDGE_PER_LEVEL = 0.9F;
	int HUNGER_STACK_PER_LEVEL = 1;
	int RECALL_PER_LEVEL = 8;
	float HOST_BONUS = 3.0F;
	int HOST_CUT = 40;
}
