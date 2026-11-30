package kr.fryingpan;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;

/** 자동 테스트에서 공격을 직접 실행하기 위한 통로 */
public final class KitchenTestHooks {
	public static void roll(PlayerEntity player) {
		GiantRoll.tryStart(player);
	}

	public static void press(PlayerEntity player) {
		PinPress.tryStart(player);
	}

	public static void bomb(PlayerEntity player) {
		TorchBomb.tryStart(player);
	}

	public static void turbo(PlayerEntity player) {
		MixerSkills.tryTurbo(player);
	}

	public static boolean spinning(net.minecraft.item.ItemStack stack) {
		return ModelFlag.isSet(stack);
	}

	public static void grab(PlayerEntity player) {
		TongsSkills.tryGrab(player);
	}

	public static void slam(PlayerEntity player) {
		TongsSkills.slam(player);
	}

	public static void struggle(net.minecraft.entity.LivingEntity held) {
		TongsSkills.struggle(held);
	}

	public static int giantPins(ServerWorld world) {
		return world.getEntitiesByType(EntityType.ITEM_DISPLAY,
				pin -> pin.getCommandTags().contains(GiantPins.TAG)).size();
	}

	private KitchenTestHooks() {
	}
}
