package kr.relic.blade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * 전투 성향 로그. 검이 주인의 싸움을 관찰해 쌓는 숫자들이다.
 * Lv.4 최종 진화 분기({@link EvolutionPath#decide})와 대사 선택이 이 값을 본다.
 *
 * <p>새 항목을 추가할 때는 필드, CODEC, {@link #with} 계열 메서드를 함께 늘린다.
 * 저장된 예전 데이터에는 0 이 들어간다 (optionalFieldOf).
 */
public record CombatLog(
		int swings,
		int whiffs,
		int mashes,
		int hits,
		int crits,
		int kills,
		int hurt,
		int parries,
		int perfectParries,
		int waves,
		int dashes,
		int absorbs) {

	public static final CombatLog EMPTY = new CombatLog(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

	public static final Codec<CombatLog> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("swings", 0).forGetter(CombatLog::swings),
			Codec.INT.optionalFieldOf("whiffs", 0).forGetter(CombatLog::whiffs),
			Codec.INT.optionalFieldOf("mashes", 0).forGetter(CombatLog::mashes),
			Codec.INT.optionalFieldOf("hits", 0).forGetter(CombatLog::hits),
			Codec.INT.optionalFieldOf("crits", 0).forGetter(CombatLog::crits),
			Codec.INT.optionalFieldOf("kills", 0).forGetter(CombatLog::kills),
			Codec.INT.optionalFieldOf("hurt", 0).forGetter(CombatLog::hurt),
			Codec.INT.optionalFieldOf("parries", 0).forGetter(CombatLog::parries),
			Codec.INT.optionalFieldOf("perfect_parries", 0).forGetter(CombatLog::perfectParries),
			Codec.INT.optionalFieldOf("waves", 0).forGetter(CombatLog::waves),
			Codec.INT.optionalFieldOf("dashes", 0).forGetter(CombatLog::dashes),
			Codec.INT.optionalFieldOf("absorbs", 0).forGetter(CombatLog::absorbs))
			.apply(i, CombatLog::new));

	/** 기록 종류 (명령어·테스트·대사에서 이름으로 쓰기 쉽게) */
	public enum Stat {
		SWINGS, WHIFFS, MASHES, HITS, CRITS, KILLS, HURT, PARRIES, PERFECT_PARRIES, WAVES, DASHES, ABSORBS
	}

	public int get(Stat stat) {
		return switch (stat) {
			case SWINGS -> swings;
			case WHIFFS -> whiffs;
			case MASHES -> mashes;
			case HITS -> hits;
			case CRITS -> crits;
			case KILLS -> kills;
			case HURT -> hurt;
			case PARRIES -> parries;
			case PERFECT_PARRIES -> perfectParries;
			case WAVES -> waves;
			case DASHES -> dashes;
			case ABSORBS -> absorbs;
		};
	}

	/** 한 항목에 n 을 더한 새 로그 (int 넘침은 막는다) */
	public CombatLog add(Stat stat, int n) {
		int[] v = toArray();
		v[stat.ordinal()] = (int) Math.min(Integer.MAX_VALUE, (long) v[stat.ordinal()] + n);
		return fromArray(v);
	}

	public CombatLog add(Stat stat) {
		return add(stat, 1);
	}

	/** 헛스윙 비율 (0~1). 휘두른 적이 없으면 0 */
	public float whiffRate() {
		return swings <= 0 ? 0.0F : Math.min(1.0F, whiffs / (float) swings);
	}

	/** 무지성 난타 비율 (0~1) */
	public float mashRate() {
		return swings <= 0 ? 0.0F : Math.min(1.0F, mashes / (float) swings);
	}

	private int[] toArray() {
		return new int[] {swings, whiffs, mashes, hits, crits, kills, hurt, parries, perfectParries, waves, dashes, absorbs};
	}

	private static CombatLog fromArray(int[] v) {
		return new CombatLog(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11]);
	}
}
