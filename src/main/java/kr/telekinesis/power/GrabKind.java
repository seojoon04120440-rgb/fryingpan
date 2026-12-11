package kr.telekinesis.power;

import kr.telekinesis.entity.TelekineticToolEntity;
import kr.telekinesis.registry.ModTags;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.jetbrains.annotations.Nullable;

/** 모드 B 로 붙잡을 수 있는 대상의 종류. */
public enum GrabKind {
	ITEM(1.0f, 0.55f),
	MOB(1.6f, 1.0f),
	PLAYER(2.2f, 1.0f);

	/** 붙잡고 있을 때 틱당 과부하 누적 기본값. */
	public final float strainCost;
	/** 투척 충돌 데미지 배율. */
	public final float impactMul;

	GrabKind(float strainCost, float impactMul) {
		this.strainCost = strainCost;
		this.impactMul = impactMul;
	}

	@Nullable
	public static GrabKind of(Entity e) {
		if (e instanceof TelekineticToolEntity) return null;
		if (e.getType().isIn(ModTags.UNGRABBABLE)) return null;
		if (e instanceof ItemEntity) return ITEM;
		if (e instanceof PlayerEntity p) return p.isSpectator() ? null : PLAYER;
		if (e instanceof LivingEntity) return MOB;
		return null;
	}

	/** 부피로 무게감을 낸다. 아이템은 1, 좀비 ~1.2, 철 골렘 ~8.8. */
	public static double heaviness(Entity e) {
		if (e instanceof ItemEntity) return 1.0;
		double vol = e.getWidth() * e.getWidth() * e.getHeight();
		return Math.max(1.0, vol / 0.6);
	}
}
