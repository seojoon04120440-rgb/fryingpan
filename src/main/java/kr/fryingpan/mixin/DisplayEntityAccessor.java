package kr.fryingpan.mixin;

import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.AffineTransformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DisplayEntity.class)
public interface DisplayEntityAccessor {
	@Invoker("setTransformation")
	void fryingpan$setTransformation(AffineTransformation transformation);

	@Invoker("setInterpolationDuration")
	void fryingpan$setInterpolationDuration(int ticks);

	@Invoker("setStartInterpolation")
	void fryingpan$setStartInterpolation(int ticks);

	@Invoker("setTeleportDuration")
	void fryingpan$setTeleportDuration(int ticks);
}
