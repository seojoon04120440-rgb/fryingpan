package kr.relic.cutscene;

/**
 * 발도 컷신 대본 (틱). 서버(DrawCutscene)와 클라이언트(카메라·화면 효과)가 같은 숫자를 본다.
 * 길이를 바꾸면 player_animations/draw.json 의 길이도 맞춘다 (tools/gen_player_anims.py 가 이 숫자를 씀).
 */
public final class DrawScript {
	private DrawScript() {
	}

	/** 손잡이를 잡는다 */
	public static final int GRIP = 16;
	/** 버티는 검을 당긴다 (작은 흔들림, 바위 갈라짐) */
	public static final int STRUGGLE = 24;
	/** 뽑아 올리는 순간: 큰 흔들림, 붉은 노이즈, 기계 재가동 */
	public static final int YANK = 46;
	/** 아이템 지급: 바위에서 검이 사라지는 바로 다음 틱에 손에 쥐어진다 */
	public static final int GIVE = YANK + 1;
	/** 머리 위로 치켜든 채 부팅 (화면 글리치) */
	public static final int RAISE = 52;
	/** 검을 내리기 시작 */
	public static final int LOWER = 66;
	/** 컷신 끝: 조작이 돌아오고 첫 부팅 대사 시작 */
	public static final int LENGTH = 76;

	/** 플레이어가 서는 자리: 검 앞 거리 (블록) */
	public static final double STAND_DISTANCE = 1.05;
}
