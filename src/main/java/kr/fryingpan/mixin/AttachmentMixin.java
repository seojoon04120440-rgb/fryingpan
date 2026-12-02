package kr.fryingpan.mixin;

import kr.fryingpan.Attachments;
import kr.fryingpan.KitchenWeapons;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.ClickType;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 인벤토리에서 무기를 우클릭: 커서의 부착물을 끼우거나, 빈 손이면 빼 낸다. */
@Mixin(ItemStack.class)
public abstract class AttachmentMixin {
	@Inject(method = "onStackClicked", at = @At("HEAD"), cancellable = true)
	private void fryingpan$attach(Slot slot, ClickType clickType, PlayerEntity player, CallbackInfoReturnable<Boolean> cir) {
		ItemStack weapon = (ItemStack) (Object) this;
		if (clickType != ClickType.RIGHT || !KitchenWeapons.isWeapon(weapon)) {
			return;
		}
		ItemStack cursor = player.currentScreenHandler.getCursorStack();
		Attachments.Def incoming = Attachments.defOfItem(cursor);
		if (incoming != null) {
			if (Attachments.attach(weapon, incoming.id())) {
				cursor.decrement(1);
				cir.setReturnValue(true);
			}
		} else if (cursor.isEmpty()) {
			String removed = Attachments.detachAny(weapon);
			if (removed != null) {
				player.currentScreenHandler.setCursorStack(new ItemStack(Attachments.def(removed).item()));
				cir.setReturnValue(true);
			}
		}
	}

	/** 무기가 제 모습으로 덮어쓴 custom_model_data 에 부착물 문자열을 다시 붙인다. (서버 쪽만) */
	@Inject(method = "inventoryTick", at = @At("TAIL"))
	private void fryingpan$keep(World world, Entity entity, int slot, boolean selected, CallbackInfo ci) {
		if (!world.isClient) {
			Attachments.keep((ItemStack) (Object) this);
		}
	}
}
