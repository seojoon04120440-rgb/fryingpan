package kr.fryingpan;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/**
 * 프라이팬 방패의 실제 막기 판정. 바닐라 방패 판정에 기대지 않고 피해를 직접 취소한다.
 * 정면(좌우 90도 안)에서 온 공격만 막고, 내구도는 닳지 않으며 도끼에도 풀리지 않는다.
 */
final class ShieldBlock {
	private ShieldBlock() {
	}

	static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !tryBlock(entity, source));
	}

	private static boolean tryBlock(LivingEntity entity, DamageSource source) {
		if (!(entity instanceof PlayerEntity player)
				|| !player.isUsingItem()
				|| !player.getActiveItem().isOf(FryingPanMod.FRYING_PAN)
				|| source.isIn(DamageTypeTags.BYPASSES_SHIELD)) {
			return false;
		}
		Vec3d from = source.getPosition();
		if (from == null || (source.getSource() instanceof PersistentProjectileEntity arrow && arrow.getPierceLevel() > 0)) {
			return false;
		}
		Vec3d look = player.getRotationVector(0.0F, player.getHeadYaw());
		Vec3d toSource = new Vec3d(from.x - player.getX(), 0.0, from.z - player.getZ());
		if (toSource.dotProduct(look) <= 0.0) {
			return false;
		}

		if (player.getWorld() instanceof ServerWorld world) {
			world.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.6F, 1.8F);
			world.spawnParticles(ParticleTypes.CRIT, player.getX() + look.x * 0.7, player.getY() + 1.2,
					player.getZ() + look.z * 0.7, 10, 0.2, 0.2, 0.2, 0.2);
		}
		if (source.getSource() instanceof LivingEntity attacker) {
			attacker.takeKnockback(0.5, player.getX() - attacker.getX(), player.getZ() - attacker.getZ());
			attacker.velocityModified = true;

			// 되받아치기: 가까이서 때린 상대에게 피해를 돌려준다. (반사 피해는 다시 반사하지 않음)
			int riposte = KitchenEnchants.level(player.getActiveItem(), KitchenEnchants.RIPOSTE);
			if (riposte > 0 && !source.isOf(DamageTypes.THORNS) && player.getWorld() instanceof ServerWorld server) {
				attacker.damage(server, server.getDamageSources().thorns(player), PanConfig.RIPOSTE_DAMAGE * riposte);
			}
		}
		return true;
	}
}
