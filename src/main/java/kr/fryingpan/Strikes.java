package kr.fryingpan;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;

/** 광역·특수공격 한 번의 타격. 날카로움, 발화, 무게 같은 인챈트를 똑같이 적용한다. */
final class Strikes {
	/** 지금 피해를 주고 있는 특수공격의 무기. 일반 근접 공격 중에는 null */
	static ItemStack weapon;

	private Strikes() {
	}

	static boolean hit(ServerWorld world, PlayerEntity attacker, ItemStack weapon, LivingEntity target, float base) {
		DamageSource source = world.getDamageSources().playerAttack(attacker);
		float weighted = base * (1.0F + PanConfig.WEIGHT_DAMAGE * KitchenEnchants.level(weapon, KitchenEnchants.WEIGHT));
		float amount = EnchantmentHelper.getDamage(world, weapon, target, source, weighted);
		Strikes.weapon = weapon;
		boolean damaged = target.damage(world, source, amount);
		Strikes.weapon = null;
		if (!damaged) {
			return false;
		}
		EnchantmentHelper.onTargetDamaged(world, target, source, weapon);
		return true;
	}

	/** (dirX, dirZ) 방향으로 밀어낸다. 밀치기 인챈트가 있으면 더 멀리. */
	static void knockback(ServerWorld world, PlayerEntity attacker, ItemStack weapon, LivingEntity target,
			double strength, double dirX, double dirZ) {
		float enchant = EnchantmentHelper.modifyKnockback(world, weapon, target,
				world.getDamageSources().playerAttack(attacker), 0.0F);
		target.takeKnockback(strength + enchant * 0.5, -dirX, -dirZ);
		target.velocityModified = true;
	}
}
