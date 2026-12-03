package kr.soundwave.mixin;

import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DisplayEntity.ItemDisplayEntity.class)
public interface ItemDisplayEntityAccessor {
	@Invoker("setItemStack")
	void soundwave$setItemStack(ItemStack stack);

	@Invoker("setTransformationMode")
	void soundwave$setTransformationMode(ModelTransformationMode mode);
}
