package kr.telekinesis.power;

import kr.telekinesis.registry.ModParticles;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** 서버에서 보내는 파티클·사운드 모음. */
public final class PsyFx {
	public static final Vector3f VIOLET = new Vector3f(0.62f, 0.30f, 1.0f);
	public static final Vector3f LAVENDER = new Vector3f(0.88f, 0.76f, 1.0f);

	private PsyFx() {
	}

	/** 오른쪽 손목(브레이슬릿) 근처 월드 좌표. */
	public static Vec3d wristPos(PlayerEntity p) {
		float yaw = p.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
		Vec3d right = new Vec3d(-MathHelper.cos(yaw), 0, -MathHelper.sin(yaw));
		double h = p.isInSneakingPose() ? 0.95 : 1.2;
		return p.getPos().add(0, h, 0).add(right.multiply(0.38)).add(p.getRotationVec(1f).multiply(0.25));
	}

	public static void sparks(ServerWorld w, Vec3d pos, int count, double spread, double speed) {
		w.spawnParticles(ModParticles.PSY_SPARK, pos.x, pos.y, pos.z, count, spread, spread, spread, speed);
	}

	public static void dust(ServerWorld w, Vec3d pos, int count, double spread) {
		w.spawnParticles(new DustColorTransitionParticleEffect(VIOLET, LAVENDER, 1.1f),
				pos.x, pos.y, pos.z, count, spread, spread, spread, 0.01);
	}

	public static void sound(ServerWorld w, Vec3d pos, SoundEvent s, float vol, float pitch) {
		w.playSound(null, pos.x, pos.y, pos.z, s, SoundCategory.PLAYERS, vol, pitch);
	}

	/** 제어 실패: 팔찌에서 보라색 스파크가 튀고 지직거림. */
	public static void deny(ServerPlayerEntity p, Text message) {
		ServerWorld w = p.getServerWorld();
		Vec3d wrist = wristPos(p);
		sparks(w, wrist, 18, 0.12, 0.18);
		dust(w, wrist, 6, 0.1);
		sound(w, wrist, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 0.9f, 1.5f);
		sound(w, wrist, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.35f, 1.8f);
		p.sendMessage(message, true);
	}

	public static void activate(ServerPlayerEntity p) {
		ServerWorld w = p.getServerWorld();
		Vec3d wrist = wristPos(p);
		sparks(w, wrist, 8, 0.08, 0.06);
		sound(w, wrist, SoundEvents.ENTITY_ILLUSIONER_CAST_SPELL, 0.55f, 1.5f);
		sound(w, wrist, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.2f);
	}

	public static void overload(ServerPlayerEntity p) {
		ServerWorld w = p.getServerWorld();
		Vec3d wrist = wristPos(p);
		sparks(w, wrist, 40, 0.25, 0.3);
		dust(w, wrist, 14, 0.25);
		sound(w, wrist, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 1.0f, 0.6f);
		sound(w, wrist, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.7f, 0.7f);
		sound(w, wrist, SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.6f, 1.6f);
	}
}
