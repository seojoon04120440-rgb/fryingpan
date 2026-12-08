package kr.soundwave.mixin;

import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.AffineTransformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DisplayEntity.class)
public interface DisplayEntityAccessor {
	@Invoker("setTransformation")
	void soundwave$setTransformation(AffineTransformation transformation);

	@Invoker("setInterpolationDuration")
	void soundwave$setInterpolationDuration(int ticks);

	@Invoker("setStartInterpolation")
	void soundwave$setStartInterpolation(int ticks);

	@Invoker("setTeleportDuration")
	void soundwave$setTeleportDuration(int ticks);

	@Invoker("setBrightness")
	void soundwave$setBrightness(Brightness brightness);

	@Invoker("setViewRange")
	void soundwave$setViewRange(float range);
}
