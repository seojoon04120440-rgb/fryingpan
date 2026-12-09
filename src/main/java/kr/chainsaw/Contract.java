package kr.chainsaw;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;

/**
 * 플레이어와 포치타의 계약 상태. 죽어도, 다시 접속해도 남는다.
 *
 * @param stage    0 아무것도 없음, 1 포치타와 함께 지내는 중, 2 각성(체인소맨)
 * @param tamedAt  포치타를 길들인 시각 (오버월드 시간, 틱)
 * @param blood    피 게이지 0~100. 변신 중에 줄고, 적을 베면 찬다.
 */
public record Contract(int stage, long tamedAt, int blood) {
	public static final int NONE = 0;
	public static final int BOUND = 1;
	public static final int AWAKENED = 2;
	public static final int MAX_BLOOD = 100;
	public static final Contract EMPTY = new Contract(NONE, 0L, MAX_BLOOD);

	public static final Codec<Contract> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.fieldOf("stage").forGetter(Contract::stage),
			Codec.LONG.fieldOf("tamed_at").forGetter(Contract::tamedAt),
			Codec.INT.fieldOf("blood").forGetter(Contract::blood)).apply(instance, Contract::new));

	public static AttachmentType<Contract> TYPE;

	static void register() {
		TYPE = AttachmentRegistry.<Contract>builder().persistent(CODEC).copyOnDeath()
				.buildAndRegister(ChainsawMod.id("contract"));
	}

	public static Contract of(PlayerEntity player) {
		return player.getAttachedOrElse(TYPE, EMPTY);
	}

	public static void set(PlayerEntity player, Contract contract) {
		player.setAttached(TYPE, contract);
	}

	public Contract withStage(int newStage) {
		return new Contract(newStage, tamedAt, blood);
	}

	public Contract withBlood(int newBlood) {
		return new Contract(stage, tamedAt, Math.max(0, Math.min(MAX_BLOOD, newBlood)));
	}

	/** 포치타와 함께 지낸 날 수 (마크 하루 = 20분) */
	public long days(ServerWorld world) {
		return Math.max(0L, (now(world) - tamedAt) / 24000L);
	}

	public static long now(ServerWorld world) {
		return world.getServer().getOverworld().getTime();
	}
}
