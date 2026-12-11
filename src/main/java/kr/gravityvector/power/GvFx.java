package kr.gravityvector.power;

import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** 서버에서 뿌리는 이펙트 모음 (파티클은 주변 모두에게 보임). */
public final class GvFx {
	public static final DustParticleEffect CYAN = new DustParticleEffect(new Vector3f(0.35f, 0.95f, 1.0f), 1.0f);
	public static final DustParticleEffect VOID = new DustParticleEffect(new Vector3f(0.18f, 0.08f, 0.35f), 1.6f);

	private GvFx() {
	}

	public static void sound(ServerWorld w, Vec3d at, SoundEvent s, float volume, float pitch) {
		w.playSound(null, at.x, at.y, at.z, s, SoundCategory.PLAYERS, volume, pitch);
	}

	public static void at(ServerWorld w, ParticleEffect p, Vec3d at, int count, double spread, double speed) {
		w.spawnParticles(p, at.x, at.y, at.z, count, spread, spread, spread, speed);
	}

	/** 중력 전환: 발밑에서 새 중력 쪽으로 흐르는 고리. */
	public static void gravityShift(ServerWorld w, Vec3d feet, Vec3d down) {
		Vec3d a = Math.abs(down.y) > 0.5 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
		Vec3d u = a.crossProduct(down).normalize();
		Vec3d v = down.crossProduct(u).normalize();
		for (int i = 0; i < 24; i++) {
			double t = i / 24.0 * MathHelper.TAU;
			Vec3d p = feet.add(u.multiply(Math.cos(t) * 0.8)).add(v.multiply(Math.sin(t) * 0.8));
			w.spawnParticles(CYAN, p.x, p.y, p.z, 1, 0, 0, 0, 0);
			w.spawnParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 0, down.x, down.y, down.z, 0.12);
		}
	}

	/** 반사 충격파: 시선 앞쪽 원반. */
	public static void reflectWave(ServerWorld w, Vec3d eye, Vec3d look, boolean perfect) {
		Vec3d a = Math.abs(look.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
		Vec3d u = a.crossProduct(look).normalize();
		Vec3d v = look.crossProduct(u).normalize();
		Vec3d c = eye.add(look.multiply(1.6));
		int n = perfect ? 36 : 22;
		double r = perfect ? 1.5 : 1.1;
		for (int i = 0; i < n; i++) {
			double t = i / (double) n * MathHelper.TAU;
			Vec3d p = c.add(u.multiply(Math.cos(t) * r)).add(v.multiply(Math.sin(t) * r));
			w.spawnParticles(perfect ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 0,
					look.x, look.y, look.z, perfect ? 0.35 : 0.2);
		}
		if (perfect) w.spawnParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
	}
}
