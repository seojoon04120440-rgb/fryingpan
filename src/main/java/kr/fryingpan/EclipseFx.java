package kr.fryingpan;

import java.util.Random;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 백식의 해체도의 3D 입체·천체·조명 연출. 반투명 무기 잔상은 쓰지 않는다.
 * 쓰는 모델(items/eclipse_cleaver.json 의 custom_model_data):
 * 공간 균열 리본(시커먼 진홍 코어 + 백은·황금 코로나 테두리의 초승달), 칠흑 원반(개기일식), 코로나 고리, 반달 검기 파동.
 */
final class EclipseFx {
	static final int RIFT = 10;
	static final int DISC = 11;
	static final int CORONA = 12;
	static final int WAVE = 13;

	static final ParticleEffect GOLD = new DustParticleEffect(0xFFD47A, 1.3F);
	static final ParticleEffect WHITE = new DustParticleEffect(0xFFF8EE, 1.4F);
	static final ParticleEffect CORE = new DustParticleEffect(0x7A0A1E, 1.2F);

	private static final Random RANDOM = new Random();

	private EclipseFx() {
	}

	private static Phantoms.Ghost spawn(ServerWorld world, int model, Vec3d pos, Quaternionf rot, float size, int life, Phantoms.Step step) {
		return Phantoms.spawn(world, FryingPanMod.ECLIPSE_CLEAVER, model, pos, rot, size, life, step);
	}

	private static float ease(double t) {
		double c = MathHelper.clamp(t, 0.0, 1.0);
		return (float) (1.0 - Math.pow(1.0 - c, 3.0));
	}

	/** 수평으로 누운 초승달(앞으로 볼록)을 fwd 축으로 roll 만큼 기울인 회전 */
	static Quaternionf crescent(Vec3d fwd, float roll) {
		return new Quaternionf().rotateAxis(roll, (float) fwd.x, (float) fwd.y, (float) fwd.z)
				.mul(HarvestPhantoms.orient(fwd, HarvestPhantoms.left(fwd)));
	}

	// ------------------------------------------------------------ 공간 균열

	/** 허공에 박힌 공간 균열 리본. 숨 쉬듯 미세하게 떨다가 터진다. */
	static Phantoms.Ghost rift(ServerWorld world, Vec3d pos, Vec3d dir, float roll, float size, int life) {
		Quaternionf rot = crescent(dir, roll);
		return spawn(world, RIFT, pos, rot, size, life, g -> g.size = size * (1.0F + 0.05F * MathHelper.sin(g.age * 1.3F)));
	}

	/** 발도의 궤적: 긴 균열 리본이 한순간 공간을 가르고, 그 선을 따라 백은·황금 불티가 남는다. */
	static void drawTrail(ServerWorld world, Vec3d chest, Vec3d fwd, double range, float roll, int life, boolean bright) {
		Vec3d mid = chest.add(fwd.multiply(range * 0.5));
		float size = (float) (range * 1.05);
		spawn(world, RIFT, mid, crescent(fwd, roll), size, Math.max(4, life / 2), g -> g.size = size * Math.min(1.0F, 0.4F + g.age * 0.3F));
		Vec3d side = HarvestPhantoms.left(fwd);
		for (double d = 1.0; d <= range; d += 0.6) {
			Vec3d at = chest.add(fwd.multiply(d)).add(side.multiply(Math.sin(d * 0.4) * 0.3));
			world.spawnParticles(WHITE, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.0);
			if (bright || ((int) (d * 10)) % 2 == 0) {
				world.spawnParticles(GOLD, at.x, at.y + 0.1, at.z, 1, 0.08, 0.05, 0.08, 0.0);
			}
		}
	}

	/** 균열이 터진다: 백은·황금 섬광과 함께 하얀 재와 불꽃으로 흩어진다. */
	static void burst(ServerWorld world, Vec3d pos, float radius) {
		world.spawnParticles(ParticleTypes.FLASH, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(ParticleTypes.WHITE_ASH, pos.x, pos.y, pos.z, 40, radius * 0.5, 0.6, radius * 0.5, 0.05);
		world.spawnParticles(GOLD, pos.x, pos.y, pos.z, 18, radius * 0.4, 0.4, radius * 0.4, 0.0);
		world.spawnParticles(WHITE, pos.x, pos.y, pos.z, 14, radius * 0.3, 0.3, radius * 0.3, 0.0);
		world.spawnParticles(ParticleTypes.SMALL_FLAME, pos.x, pos.y, pos.z, 10, radius * 0.3, 0.3, radius * 0.3, 0.06);
		ShearSkills.play(world, pos, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.8F, 1.5F);
		ShearSkills.play(world, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.6F, 1.2F);
	}

	/** 처치한 적이 하얀 잿더미로 흩어진다. */
	static void ash(ServerWorld world, Vec3d pos, float scale) {
		world.spawnParticles(ParticleTypes.WHITE_ASH, pos.x, pos.y, pos.z, (int) (60 * scale), 0.4, 0.7, 0.4, 0.04);
		world.spawnParticles(WHITE, pos.x, pos.y, pos.z, (int) (16 * scale), 0.3, 0.6, 0.3, 0.0);
		world.spawnParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 4, 0.2, 0.4, 0.2, 0.01);
		ShearSkills.play(world, pos, SoundEvents.BLOCK_SAND_BREAK, 1.0F, 0.6F);
	}

	static void cutSparks(ServerWorld world, Vec3d pos) {
		world.spawnParticles(WHITE, pos.x, pos.y, pos.z, 6, 0.25, 0.35, 0.25, 0.0);
		world.spawnParticles(GOLD, pos.x, pos.y, pos.z, 6, 0.25, 0.35, 0.25, 0.0);
		world.spawnParticles(CORE, pos.x, pos.y, pos.z, 4, 0.2, 0.3, 0.2, 0.0);
	}

	// ------------------------------------------------------------ 우클릭: 코로나 호 참격

	/** 백은 코로나가 감도는 검은 반달 검기 파동. 위치는 매 틱 호출한 쪽이 옮긴다. */
	static Phantoms.Ghost wave(ServerWorld world, Vec3d pos, Vec3d dir, int life) {
		Quaternionf rot = crescent(dir, 0.0F);
		return spawn(world, WAVE, pos, rot, 4.0F, life, g -> g.size = 4.0F + 5.0F * ease(g.age / 6.0));
	}

	static void waveEdge(ServerWorld world, Vec3d front, Vec3d dir, double halfWidth) {
		Vec3d side = HarvestPhantoms.left(dir);
		for (double s = -halfWidth; s <= halfWidth; s += 0.8) {
			double bow = -Math.pow(s / halfWidth, 2.0) * 1.2;
			Vec3d at = front.add(side.multiply(s)).add(dir.multiply(bow));
			world.spawnParticles(Math.abs(s) > halfWidth * 0.6 ? GOLD : WHITE, at.x, at.y, at.z, 1, 0.05, 0.15, 0.05, 0.0);
		}
	}

	/** 몸을 돌리는 순간 발밑을 한 바퀴 도는 반달 균열 */
	static void arcSpin(ServerWorld world, PlayerEntity player) {
		Vec3d c = player.getPos().add(0.0, 1.0, 0.0);
		float yaw = player.getYaw();
		spawn(world, RIFT, c, new Quaternionf(), 3.2F, 7, g -> {
			Vec3d d = Vec3d.fromPolar(0.0F, yaw - 160.0F + g.age * 48.0F);
			g.pos = c.add(d.multiply(1.4));
			g.rot = crescent(d, 0.15F);
		});
	}

	// ------------------------------------------------------------ Z 직시의 섬광

	static void flash(ServerWorld world, PlayerEntity player, double range) {
		Vec3d fwd = player.getRotationVector();
		Vec3d eye = player.getEyePos();
		Quaternionf face = Phantoms.facing(player.getYaw()).rotateX((float) Math.toRadians(player.getPitch()));
		for (int i = 0; i < 2; i++) {
			double dist = 1.6 + i * 2.2;
			float grow = (float) (range * (0.55 + i * 0.35));
			Vec3d at = eye.add(fwd.multiply(dist));
			LegendFx.later(world, i * 2, () -> spawn(world, CORONA, at, face, 1.0F, 10,
					g -> g.size = 1.0F + grow * ease(g.age / 7.0)));
		}
		for (int i = 1; i <= 3; i++) {
			Vec3d at = eye.add(fwd.multiply(range * i / 3.5));
			world.spawnParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			world.spawnParticles(WHITE, at.x, at.y, at.z, 14, i * 0.6, i * 0.4, i * 0.6, 0.0);
			world.spawnParticles(GOLD, at.x, at.y, at.z, 10, i * 0.6, i * 0.4, i * 0.6, 0.0);
		}
	}

	// ------------------------------------------------------------ X 도약 발도

	static void leapTrail(ServerWorld world, Vec3d pos, Vec3d dir) {
		world.spawnParticles(WHITE, pos.x, pos.y + 1.0, pos.z, 4, 0.3, 0.4, 0.3, 0.0);
		world.spawnParticles(GOLD, pos.x, pos.y + 1.0, pos.z, 3, 0.3, 0.4, 0.3, 0.0);
		world.spawnParticles(ParticleTypes.WHITE_ASH, pos.x, pos.y + 0.8, pos.z, 8, 0.4, 0.4, 0.4, 0.02);
	}

	// ------------------------------------------------------------ V 코로나의 열기 장막

	static void veil(ServerWorld world, PlayerEntity player, double radius, int ticks) {
		float ground = (float) (radius * 2.2);
		spawn(world, CORONA, player.getPos(), Phantoms.flat(), ground, ticks, g -> {
			g.pos = player.getPos().add(0.0, 0.08, 0.0);
			g.rot = Phantoms.flat().rotateZ(g.age * 0.06F);
			g.size = ground * (1.0F + 0.03F * MathHelper.sin(g.age * 0.4F));
		});
		float crown = (float) (radius * 1.5);
		spawn(world, CORONA, player.getPos(), Phantoms.flat(), crown, ticks, g -> {
			g.pos = player.getPos().add(0.0, 2.7 + 0.1 * Math.sin(g.age * 0.15), 0.0);
			g.rot = Phantoms.flat().rotateZ(-g.age * 0.09F);
		});
		LegendFx.shockwave(world, player.getPos(), radius, 5, 0.2, GOLD, WHITE);
	}

	static void veilPulse(ServerWorld world, Vec3d center, double radius) {
		for (int i = 0; i < 20; i++) {
			double a = Math.PI * 2.0 * i / 20 + RANDOM.nextDouble() * 0.2;
			double y = 0.3 + RANDOM.nextDouble() * 2.4;
			world.spawnParticles(i % 2 == 0 ? GOLD : WHITE, center.x + Math.cos(a) * radius, center.y + y, center.z + Math.sin(a) * radius,
					1, 0.05, 0.2, 0.05, 0.0);
		}
		world.spawnParticles(ParticleTypes.WHITE_ASH, center.x, center.y + 1.5, center.z, 12, radius * 0.5, 1.0, radius * 0.5, 0.02);
	}

	static void incinerate(ServerWorld world, Vec3d pos) {
		world.spawnParticles(ParticleTypes.SMALL_FLAME, pos.x, pos.y, pos.z, 8, 0.15, 0.15, 0.15, 0.04);
		world.spawnParticles(ParticleTypes.WHITE_ASH, pos.x, pos.y, pos.z, 10, 0.2, 0.2, 0.2, 0.02);
		ShearSkills.play(world, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.5F, 1.6F);
	}

	// ------------------------------------------------------------ G 검은 솥뚜껑의 낙하

	/** 하늘에서 거대한 칠흑 원반(개기일식)이 코로나를 두른 채 내려앉는다. 땅에는 먼저 그림자 고리가 번진다. */
	static void lid(ServerWorld world, Vec3d center, double radius, int fall) {
		float disc = (float) (radius * 2.3);
		float crown = (float) (radius * 2.9);
		int life = fall + 22;
		double top = 12.0;
		spawn(world, DISC, center.add(0.0, top, 0.0), Phantoms.flat(), disc, life, g -> {
			double t = Math.min(1.0, g.age / (double) fall);
			g.pos = center.add(0.0, 0.35 + top * (1.0 - t * t), 0.0);
			g.rot = Phantoms.flat().rotateZ(g.age * 0.03F);
		});
		spawn(world, CORONA, center.add(0.0, top, 0.0), Phantoms.flat(), crown, life, g -> {
			double t = Math.min(1.0, g.age / (double) fall);
			g.pos = center.add(0.0, 0.45 + top * (1.0 - t * t), 0.0);
			g.rot = Phantoms.flat().rotateZ(-g.age * 0.08F);
		});
		spawn(world, CORONA, center.add(0.0, 0.06, 0.0), Phantoms.flat(), 1.0F, fall + 2,
				g -> g.size = 1.0F + crown * ease(g.age / (double) fall));
	}

	static void lidImpact(ServerWorld world, Vec3d center, double radius) {
		world.spawnParticles(ParticleTypes.FLASH, center.x, center.y + 0.5, center.z, 1, 0.0, 0.0, 0.0, 0.0);
		LegendFx.shockwave(world, center, radius + 1.5, 7, 0.15, WHITE, GOLD);
		world.spawnParticles(ParticleTypes.WHITE_ASH, center.x, center.y + 0.6, center.z, 80, radius * 0.6, 0.5, radius * 0.6, 0.05);
		world.spawnParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y + 0.3, center.z, 20, radius * 0.5, 0.2, radius * 0.5, 0.02);
	}

	// ------------------------------------------------------------ B 개기일식 강림

	/** 시전자의 등 뒤에 작은 개기일식(칠흑 원반 + 코로나)이 떠올라 일식이 걷힐 때까지 따라다닌다. */
	static void descent(ServerWorld world, PlayerEntity player, int ticks) {
		spawn(world, DISC, player.getPos(), Phantoms.facing(player.getYaw()), 1.5F, ticks, g -> {
			if (!EclipseSkills.eclipsing(player) && g.age > 20) {
				g.kill();
				return;
			}
			Vec3d back = HarvestPhantoms.forward(player).multiply(-0.55);
			g.pos = player.getPos().add(back).add(0.0, 2.45 + 0.06 * Math.sin(g.age * 0.12), 0.0);
			g.rot = Phantoms.facing(player.getYaw());
		});
		spawn(world, CORONA, player.getPos(), Phantoms.facing(player.getYaw()), 2.2F, ticks, g -> {
			if (!EclipseSkills.eclipsing(player) && g.age > 20) {
				g.kill();
				return;
			}
			Vec3d back = HarvestPhantoms.forward(player).multiply(-0.6);
			g.pos = player.getPos().add(back).add(0.0, 2.45 + 0.06 * Math.sin(g.age * 0.12), 0.0);
			g.rot = Phantoms.facing(player.getYaw()).rotateZ(g.age * 0.05F);
		});
		Vec3d at = player.getPos();
		world.spawnParticles(ParticleTypes.FLASH, at.x, at.y + 2.0, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		LegendFx.shockwave(world, at, 9.0, 8, 0.2, GOLD, WHITE);
		LegendFx.pillar(world, at, 8.0, 0.5, WHITE, GOLD);
	}

	/** 개기일식 중 시전자 둘레에 떠도는 백은·황금 불티와 내려앉는 하얀 재 */
	static void radiance(ServerWorld world, PlayerEntity player, int now) {
		double a = now * 0.21;
		world.spawnParticles(GOLD, player.getX() + Math.cos(a) * 1.1, player.getY() + 1.2, player.getZ() + Math.sin(a) * 1.1,
				1, 0.05, 0.3, 0.05, 0.0);
		world.spawnParticles(WHITE, player.getX() - Math.cos(a) * 1.1, player.getY() + 1.2, player.getZ() - Math.sin(a) * 1.1,
				1, 0.05, 0.3, 0.05, 0.0);
		world.spawnParticles(ParticleTypes.WHITE_ASH, player.getX(), player.getY() + 3.0, player.getZ(), 4, 3.0, 0.5, 3.0, 0.01);
	}

	static void gazeBurn(ServerWorld world, LivingEntity target) {
		Vec3d eye = target.getEyePos();
		world.spawnParticles(WHITE, eye.x, eye.y, eye.z, 4, 0.15, 0.1, 0.15, 0.0);
		world.spawnParticles(ParticleTypes.SMALL_FLAME, eye.x, eye.y, eye.z, 2, 0.15, 0.1, 0.15, 0.01);
	}

	static void scorchTick(ServerWorld world, LivingEntity target) {
		world.spawnParticles(ParticleTypes.WHITE_ASH, target.getX(), target.getBodyY(0.6), target.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
		world.spawnParticles(ParticleTypes.SMALL_FLAME, target.getX(), target.getBodyY(0.5), target.getZ(), 2, 0.25, 0.35, 0.25, 0.01);
		world.spawnParticles(GOLD, target.getX(), target.getBodyY(0.5), target.getZ(), 2, 0.25, 0.35, 0.25, 0.0);
	}

	// ------------------------------------------------------------ F 태양을 품은 백식의 만찬

	/**
	 * 머리 위 하늘에 초거대 개기일식(칠흑 원반 + 코로나)이 떠오르고, 발밑에 코로나 문양이 번진다.
	 * 취소할 수 있게 환영을 돌려준다.
	 */
	static Phantoms.Ghost[] finaleSky(ServerWorld world, Vec3d center, double radius, int charge, int linger) {
		int total = charge + linger;
		Phantoms.Ghost[] ghosts = new Phantoms.Ghost[3];
		float disc = 16.0F;
		ghosts[0] = spawn(world, DISC, center.add(0.0, 16.0, 0.0), Phantoms.flat(), 1.0F, total, g -> {
			g.size = disc * ease(g.age / (double) charge);
			g.pos = center.add(0.0, 16.0 - 4.0 * ease(g.age / (double) total), 0.0);
			g.rot = Phantoms.flat().rotateZ(g.age * 0.02F);
		});
		ghosts[1] = spawn(world, CORONA, center.add(0.0, 16.0, 0.0), Phantoms.flat(), 1.0F, total, g -> {
			g.size = (disc + 8.0F) * ease(g.age / (double) charge) * (1.0F + 0.04F * MathHelper.sin(g.age * 0.5F));
			g.pos = center.add(0.0, 16.1 - 4.0 * ease(g.age / (double) total), 0.0);
			g.rot = Phantoms.flat().rotateZ(-g.age * 0.05F);
		});
		float ground = (float) (radius * 2.3);
		ghosts[2] = spawn(world, CORONA, center.add(0.0, 0.08, 0.0), Phantoms.flat(), 1.0F, total,
				g -> {
					g.size = ground * ease(g.age / (double) charge);
					g.rot = Phantoms.flat().rotateZ(g.age * 0.04F);
				});
		return ghosts;
	}

	/** 궁극기의 균열은 사방에서 제멋대로 갈라진다. */
	static Vec3d randomDir() {
		double a = RANDOM.nextDouble() * Math.PI * 2.0;
		return new Vec3d(Math.cos(a), 0.0, Math.sin(a));
	}

	static float randomRoll() {
		return (float) ((RANDOM.nextDouble() - 0.5) * 2.8);
	}

	static Vec3d randomSpot(Vec3d center, double radius) {
		double a = RANDOM.nextDouble() * Math.PI * 2.0;
		double r = 1.5 + Math.sqrt(RANDOM.nextDouble()) * (radius - 1.5);
		return center.add(Math.cos(a) * r, 0.8 + RANDOM.nextDouble() * 1.6, Math.sin(a) * r);
	}

	static void finaleBlast(ServerWorld world, Vec3d center, double radius) {
		for (int i = 0; i < 4; i++) {
			double a = Math.PI * 0.5 * i;
			Vec3d at = center.add(Math.cos(a) * radius * 0.5, 1.2, Math.sin(a) * radius * 0.5);
			world.spawnParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		world.spawnParticles(ParticleTypes.FLASH, center.x, center.y + 1.5, center.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.6, center.z, 1, 0.0, 0.0, 0.0, 0.0);
		LegendFx.shockwave(world, center, radius + 3.0, 9, 0.2, WHITE, GOLD);
		world.spawnParticles(ParticleTypes.WHITE_ASH, center.x, center.y + 1.5, center.z, 220, radius * 0.6, 1.5, radius * 0.6, 0.06);
		LegendFx.burst(world, center.add(0.0, 1.0, 0.0), 60, 0.8, GOLD);
		LegendFx.slam(world, center, 1.5F);
		ShearSkills.play(world, center, SoundEvents.ITEM_TRIDENT_THUNDER.value(), 1.2F, 0.8F);
		ShearSkills.play(world, center, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.4F, 0.6F);
	}
}
