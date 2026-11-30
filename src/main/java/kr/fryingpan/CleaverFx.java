package kr.fryingpan;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** 중식도 효과음, 은백색·붉은색 검기, 바닥 균열, 모션 전송 */
final class CleaverFx {
	static final ParticleEffect SILVER = new DustParticleEffect(0xE6F0FF, 0.7F);
	static final ParticleEffect RED = new DustParticleEffect(0xE01822, 0.8F);

	private CleaverFx() {
	}

	static void send(PlayerEntity player, int anim, boolean includeSelf) {
		if (!(player.getWorld() instanceof ServerWorld)) {
			return;
		}
		CleaverAnimPayload payload = new CleaverAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, CleaverAnimPayload.ID)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (includeSelf && player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, CleaverAnimPayload.ID)) {
			ServerPlayNetworking.send(self, payload);
		}
	}

	/** 칼날이 지나간 자리를 따라 호를 그리는 검기. 0: 오른쪽 위→왼쪽 아래, 1: 왼쪽 아래→오른쪽 위, 2: 위→아래 */
	static void arc(ServerWorld world, PlayerEntity player, int step) {
		Vec3d forward = Vec3d.fromPolar(player.getPitch() * 0.5F, player.getYaw());
		Vec3d right = Vec3d.fromPolar(0.0F, player.getYaw() + 90.0F);
		Vec3d up = right.crossProduct(forward);
		Vec3d across = step == 2 ? up : right.multiply(0.8).add(up.multiply(step == 0 ? 0.6 : -0.6)).normalize();
		Vec3d center = player.getEyePos().add(0.0, -0.35, 0.0).add(forward.multiply(0.6));
		for (int i = 0; i <= 18; i++) {
			double angle = Math.toRadians(-70.0 + 140.0 * i / 18.0);
			Vec3d at = center.add(forward.multiply(Math.cos(angle) * 1.7)).add(across.multiply(Math.sin(angle) * 1.5));
			world.spawnParticles(SILVER, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
			if (i % 2 == 0) {
				Vec3d inner = at.subtract(forward.multiply(0.18));
				world.spawnParticles(RED, inner.x, inner.y, inner.z, 1, 0.02, 0.02, 0.02, 0.0);
			}
		}
	}

	/** 앞으로 뻗어 나가는 바닥 균열 */
	static void crack(ServerWorld world, Vec3d start, Vec3d forward, double range) {
		for (double d = 1.0; d <= range; d += 0.4) {
			Vec3d at = start.add(forward.multiply(d));
			BlockPos below = BlockPos.ofFloored(at.x, at.y - 0.2, at.z);
			BlockState state = world.getBlockState(below);
			if (!state.isAir()) {
				world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, state),
						at.x, at.y + 0.1, at.z, 8, 0.2, 0.05, 0.2, 0.1);
			}
			world.spawnParticles(RED, at.x, at.y + 0.15, at.z, 2, 0.1, 0.02, 0.1, 0.0);
			if (((int) (d * 2.5)) % 3 == 0) {
				world.spawnParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y + 0.5, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
	}

	static void play(ServerWorld world, Vec3d at, RegistryEntry<SoundEvent> sound, float volume, float pitch) {
		play(world, at, sound.value(), volume, pitch);
	}

	static void play(ServerWorld world, Vec3d at, SoundEvent sound, float volume, float pitch) {
		world.playSound(null, at.x, at.y, at.z, sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
