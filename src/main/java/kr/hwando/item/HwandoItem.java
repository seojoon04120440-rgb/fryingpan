package kr.hwando.item;

import java.util.List;

import kr.hwando.HwandoBridge;
import kr.hwando.combat.HwandoConfig;
import kr.hwando.combat.HwandoManager;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;

public class HwandoItem extends SwordItem {
	public HwandoItem(Settings settings) {
		super(DarkSteelMaterial.INSTANCE, HwandoConfig.WEAPON_DAMAGE, HwandoConfig.WEAPON_SPEED, settings);
	}

	public static boolean isHwando(ItemStack stack) {
		return stack.getItem() instanceof HwandoItem;
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if (hand != Hand.MAIN_HAND) {
			return TypedActionResult.pass(stack);
		}
		if (HwandoBridge.isExhausted(user)) {
			return TypedActionResult.fail(stack);
		}
		if (user instanceof ServerPlayerEntity player) {
			HwandoManager.draw(player);
		} else if (world.isClient) {
			HwandoBridge.clientGuardStart(user);
		}
		user.setCurrentHand(hand);
		return TypedActionResult.consume(stack);
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.BLOCK;
	}

	@Override
	public int getMaxUseTime(ItemStack stack) {
		return 72000;
	}

	/** 닳지 않는 무기는 바닐라가 마법 부여를 막으므로 직접 허락한다. */
	@Override
	public boolean isEnchantable(ItemStack stack) {
		return true;
	}

	@Override
	public boolean allowNbtUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
		tooltip.add(Text.translatable("item.hwando_art.hwando.desc").formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
		tooltip.add(Text.translatable("item.hwando_art.hwando.attack").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("item.hwando_art.hwando.guard").formatted(Formatting.GRAY));
	}
}
