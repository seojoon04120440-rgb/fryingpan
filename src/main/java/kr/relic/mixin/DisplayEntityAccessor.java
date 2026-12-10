package kr.relic.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.AffineTransformation;

/** 디스플레이 엔티티의 비공개 설정 함수 (3D 환영용) */
@Mixin(DisplayEntity.class)
public interface DisplayEntityAccessor {
	@Invoker("setTransformation")
	void relicblade$setTransformation(AffineTransformation transformation);

	@Invoker("setInterpolationDuration")
	void relicblade$setInterpolationDuration(int ticks);

	@Invoker("setStartInterpolation")
	void relicblade$setStartInterpolation(int ticks);

	@Invoker("setTeleportDuration")
	void relicblade$setTeleportDuration(int ticks);

	@Invoker("setBrightness")
	void relicblade$setBrightness(Brightness brightness);

	@Invoker("setBillboardMode")
	void relicblade$setBillboardMode(DisplayEntity.BillboardMode mode);

	@Invoker("setViewRange")
	void relicblade$setViewRange(float range);
}
