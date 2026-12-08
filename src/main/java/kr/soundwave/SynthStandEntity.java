package kr.soundwave;

import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

/** 펼친 스테이지 신디사이저 앞자리: 의자 없이 발을 바닥에 딛고 서서 친다. */
public class SynthStandEntity extends StageMountEntity {
	public SynthStandEntity(EntityType<? extends SynthStandEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected double riderHeight() {
		return 0.6;
	}
}
