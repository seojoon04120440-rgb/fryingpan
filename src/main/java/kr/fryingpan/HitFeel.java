package kr.fryingpan;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/** 근접 타격이 들어가면 파편과 묵직한 소리, 화면 흔들림을 더한다. */
final class HitFeel {
	private HitFeel() {
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (blocked || taken <= 0.0F || !source.isOf(DamageTypes.PLAYER_ATTACK) || Strikes.weapon != null
					|| !(source.getAttacker() instanceof PlayerEntity player)
					|| !(entity.getWorld() instanceof ServerWorld world)) {
				return;
			}
			ItemStack weapon = player.getMainHandStack();
			if (AttackPace.interval(weapon) == 0) {
				return;
			}
			float strength = strength(weapon);
			Vec3d at = entity.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 3 + (int) (strength * 8), 0.2, 0.3, 0.2, 0.45);
			if (strength >= 0.5F) {
				world.spawnParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0.0);
				world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK,
						SoundCategory.PLAYERS, 0.7F, 0.8F);
			}
			shake(player, strength);
		});
	}

	private static float strength(ItemStack weapon) {
		if (weapon.isOf(FryingPanMod.FRYING_PAN) || weapon.isOf(FryingPanMod.INDUCTION)
				|| weapon.isOf(FryingPanMod.MEAT_TENDERIZER)) {
			return 1.0F;
		}
		if (weapon.isOf(FryingPanMod.KITCHEN_TONGS) || weapon.isOf(FryingPanMod.CHINESE_CLEAVER)) {
			return 0.75F;
		}
		return weapon.isOf(FryingPanMod.HAND_MIXER) ? 0.12F : 0.35F;
	}

	static void shake(PlayerEntity player, float strength) {
		if (player instanceof ServerPlayerEntity server && server.networkHandler != null
				&& ServerPlayNetworking.canSend(server, HitFeelPayload.ID)) {
			ServerPlayNetworking.send(server, new HitFeelPayload(strength));
		}
	}
}
