package kr.soundwave;

import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

/** 펼친 DJ 컨트롤러 앞자리: 덱 앞에 서서 조그 휠과 패드를 다룬다. */
public class DjStandEntity extends StageMountEntity {
	public DjStandEntity(EntityType<? extends DjStandEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected double riderHeight() {
		return 0.6;
	}
}
