package kr.fryingpan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** 플레이어의 단골 등급 기록: 배달한 횟수와 다음 손님을 부를 수 있는 월드 시간 */
public record KitchenRank(int served, long nextCall) {
	/** 등급이 오르는 배달 횟수 */
	public static final int[] STEPS = {0, 3, 8, 15, 30};
	public static final KitchenRank NEW = new KitchenRank(0, 0L);
	public static final Codec<KitchenRank> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.fieldOf("served").forGetter(KitchenRank::served),
			Codec.LONG.fieldOf("next_call").forGetter(KitchenRank::nextCall))
			.apply(instance, KitchenRank::new));

	public static int level(int served) {
		int level = 0;
		while (level + 1 < STEPS.length && served >= STEPS[level + 1]) {
			level++;
		}
		return level;
	}

	public int level() {
		return level(this.served);
	}
}
