package kr.relic.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;

@Mixin(DisplayEntity.ItemDisplayEntity.class)
public interface ItemDisplayEntityAccessor {
	@Invoker("setItemStack")
	void relicblade$setItemStack(ItemStack stack);

	@Invoker("setTransformationMode")
	void relicblade$setTransformationMode(ModelTransformationMode mode);
}
