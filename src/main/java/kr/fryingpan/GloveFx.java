package kr.fryingpan;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;

/** 장갑 효과음, 분홍 파티클, 모션 전송, 방어구를 무시하는 파열 피해 */
final class GloveFx {
	static final RegistryKey<DamageType> RUBBER_BURST =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("rubber_burst"));
	static final ParticleEffect PINK = new DustParticleEffect(0xFF5FA2, 1.4F);
	static final ParticleEffect WHITE = new DustParticleEffect(0xF4F8FF, 1.2F);

	private GloveFx() {
	}

	/** 방어구를 무시하는 고무 파열 피해 */
	static DamageSource burst(ServerWorld world, PlayerEntity attacker) {
		return new DamageSource(
				world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(RUBBER_BURST), attacker);
	}

	static void send(PlayerEntity player, int anim, boolean includeSelf) {
		if (!(player.getWorld() instanceof ServerWorld)) {
			return;
		}
		GloveAnimPayload payload = new GloveAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, GloveAnimPayload.ID)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (includeSelf && player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, GloveAnimPayload.ID)) {
			ServerPlayNetworking.send(self, payload);
		}
	}

	/** 바닥과 수평으로 퍼지는 분홍 충격파 */
	static void ring(ServerWorld world, Vec3d center, double radius, int count) {
		for (int i = 0; i < count; i++) {
			double angle = Math.PI * 2.0 * i / count;
			world.spawnParticles(PINK, center.x + Math.cos(angle) * radius, center.y,
					center.z + Math.sin(angle) * radius, 2, 0.05, 0.05, 0.05, 0.0);
		}
	}

	static void play(ServerWorld world, PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		world.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
