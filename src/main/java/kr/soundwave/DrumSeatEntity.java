package kr.soundwave;

import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

/** 펼친 드럼 세트의 의자: 엉덩이가 바닥 위 9.5픽셀에 오도록 앉는다 (gen_drums.HIP). */
public class DrumSeatEntity extends StageMountEntity {
	public static final double SEAT_HEIGHT = 9.5 / 16.0 + 0.6 - 0.75;

	public DrumSeatEntity(EntityType<? extends DrumSeatEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected double riderHeight() {
		return SEAT_HEIGHT;
	}
}
