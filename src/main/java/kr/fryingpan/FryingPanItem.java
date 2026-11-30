package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

public class FryingPanItem extends Item {
	public FryingPanItem(Settings settings) {
		super(settings);
	}

	// ---- 우클릭 꾹 = 방패 ----
	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND) {
			return ActionResult.PASS;
		}
		user.setCurrentHand(hand);
		return ActionResult.CONSUME;
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.BLOCK;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	// ---- 크리티컬: 바닐라 1.5배 대신 CRIT_MULTIPLIER 배 ----
	@Override
	public float getBonusAttackDamage(Entity target, float baseAttackDamage, DamageSource damageSource) {
		if (!(damageSource.getAttacker() instanceof PlayerEntity player)
				|| !isCritical(player, target, baseAttackDamage)) {
			return 0.0F;
		}
		if (player.getWorld() instanceof ServerWorld world) {
			world.playSound(null, target.getX(), target.getY(), target.getZ(),
					SoundEvents.BLOCK_BELL_USE, SoundCategory.PLAYERS, 1.5F, 1.2F);
			world.spawnParticles(ParticleTypes.FLAME, target.getX(), target.getBodyY(0.7), target.getZ(),
					20, 0.2, 0.2, 0.2, 0.15);
		}
		// 바닐라가 이 값을 더한 뒤 1.5를 곱하므로, 최종값이 CRIT_MULTIPLIER 배가 되도록 맞춘다.
		return baseAttackDamage * (PanConfig.CRIT_MULTIPLIER / 1.5F - 1.0F);
	}

	/** 바닐라 크리티컬과 같은 조건: 공격 게이지가 찬 상태로, 떨어지면서 때리기 */
	private static boolean isCritical(PlayerEntity player, Entity target, float baseAttackDamage) {
		return target instanceof LivingEntity
				&& baseAttackDamage > player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE) * 0.848
				&& player.fallDistance > 0.0F
				&& !player.isOnGround()
				&& !player.isClimbing()
				&& !player.isTouchingWater()
				&& !player.hasStatusEffect(StatusEffects.BLINDNESS)
				&& !player.hasVehicle()
				&& !player.isSprinting();
	}

	// ---- 맞췄을 때 "깡!" ----
	@Override
	public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		float pitch = 1.5F + attacker.getRandom().nextFloat() * 0.3F;
		target.getWorld().playSound(null, target.getX(), target.getY(), target.getZ(),
				SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.45F, pitch);
		return true;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.critical").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.block").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.special").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.drop.frying_pan").formatted(Formatting.GREEN));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
