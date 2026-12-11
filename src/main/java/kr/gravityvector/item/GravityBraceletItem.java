package kr.gravityvector.item;

import dev.emi.trinkets.api.SlotReference;
import dev.emi.trinkets.api.TrinketItem;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 그래비티 벡터 브레이슬릿. Trinkets {@code offhand/bracelet} (왼쪽 손목) 칸 전용이라
 * 염력 브레이슬릿(오른쪽 손목)과 함께 찰 수 있다.
 */
public class GravityBraceletItem extends TrinketItem {
	public GravityBraceletItem(Settings settings) {
		super(settings);
	}

	@Override
	public void onEquip(ItemStack stack, SlotReference slot, LivingEntity entity) {
		World world = entity.getWorld();
		if (!world.isClient) {
			world.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
					SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 0.6f, 1.8f);
		}
	}

	@Override
	public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
		tooltip.add(Text.translatable("tooltip.gravityvector.slot").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("tooltip.gravityvector.gravity").formatted(Formatting.AQUA));
		tooltip.add(Text.translatable("tooltip.gravityvector.gravity_reset").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.gravityvector.reflect").formatted(Formatting.AQUA));
		tooltip.add(Text.translatable("tooltip.gravityvector.singularity").formatted(Formatting.AQUA));
	}
}
