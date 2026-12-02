package kr.fryingpan.mixin;

import kr.fryingpan.Attachments;
import kr.fryingpan.KitchenWeapons;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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
		String incoming = Attachments.idOfItem(cursor);
		if (incoming != null) {
			if (Attachments.of(weapon) == null && Attachments.attach(weapon, incoming)) {
				cursor.decrement(1);
				cir.setReturnValue(true);
			}
		} else if (cursor.isEmpty()) {
			String removed = Attachments.detach(weapon);
			if (removed != null) {
				player.currentScreenHandler.setCursorStack(new ItemStack(Attachments.itemOf(removed)));
				cir.setReturnValue(true);
			}
		}
	}
}
