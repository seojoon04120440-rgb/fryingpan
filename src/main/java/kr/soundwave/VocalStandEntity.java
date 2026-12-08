package kr.soundwave;

import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

/** 펼친 마이크 스탠드 앞자리: 스탠드 앞에 서서 노래한다. */
public class VocalStandEntity extends StageMountEntity {
	public VocalStandEntity(EntityType<? extends VocalStandEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected double riderHeight() {
		return 0.6;
	}
}
