package kr.fryingpan;

import java.util.Random;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 심연의 연회 윤회낫의 반투명 3D 양날낫 환영. 숨통을 베는 적월의 날(진홍)과 영혼을 되감는 날(창백한 혼백)을 월드에 띄워 움직인다.
 * 칼 모델은 끝이 위(+Y), 납작한 면이 앞뒤(±Z)이다. {@link HarvestPhantoms#orient} 로 끝 방향과 폭 방향을 정한다.
 */
final class RevolvePhantoms {
	// custom_model_data (items/revolving_scythe.json)
	static final int NIGHT = 10;
	static final int DAWN = 11;
	static final int ARC_NIGHT = 12;
	static final int ARC_DAWN = 13;
	static final int RING = 14;

	private static final Random RANDOM = new Random();

	private RevolvePhantoms() {
	}

	static Phantoms.Ghost knife(ServerWorld world, Vec3d pos, Quaternionf rot, float size, int life, boolean dawn, Phantoms.Step step) {
		return Phantoms.spawn(world, FryingPanMod.REVOLVING_SCYTHE, dawn ? DAWN : NIGHT, pos, rot, size, life, step);
	}

	static Phantoms.Ghost ring(ServerWorld world, Vec3d pos, float size, int life, double spin, Phantoms.Step follow) {
		Phantoms.Ghost ghost = Phantoms.spawn(world, FryingPanMod.REVOLVING_SCYTHE, RING, pos, Phantoms.flat(), size, life, null);
		ghost.step = g -> {
			if (follow != null) {
				follow.run(g);
			}
			g.rot = Phantoms.flat().rotateZ((float) (g.age * spin));
		};
		return ghost;
	}

	private static float ease(double t) {
		double c = MathHelper.clamp(t, 0.0, 1.0);
		return (float) (1.0 - Math.pow(1.0 - c, 3.0));
	}

	/** 끝이 tip 방향을 가리키고 납작한 면이 side 쪽을 향하는 회전 */
	static Quaternionf aim(Vec3d tip, Vec3d side) {
		return HarvestPhantoms.orient(tip, side);
	}

	/** 초승달 베기 자국. roll 은 앞 방향 축으로 기울이는 각도(라디안) */
	static void arc(ServerWorld world, Vec3d center, Vec3d fwd, float size, int life, float roll, boolean dawn) {
		Quaternionf rot = new Quaternionf().rotateAxis(roll, (float) fwd.x, (float) fwd.y, (float) fwd.z)
				.mul(HarvestPhantoms.orient(fwd, HarvestPhantoms.left(fwd)));
		Phantoms.spawn(world, FryingPanMod.REVOLVING_SCYTHE, dawn ? ARC_DAWN : ARC_NIGHT, center, rot, size, life, null);
	}

	// ------------------------------------------------------------ 회전 도우미

	/** 몸 앞의 세로 평면에서 자루 가운데를 축으로 도는 회전 (바로 보면 ㄱㄴ 모양이 풍차처럼 돈다). */
	private static Quaternionf twirl(double yaw, double angle) {
		return Phantoms.facing(yaw).rotateZ((float) angle);
	}

	/** 자루를 눕혀 수평으로 프로펠러처럼 도는 회전 */
	private static Quaternionf propeller(double angle) {
		return new Quaternionf().rotationY((float) angle).rotateZ((float) (Math.PI / 2.0));
	}

	/** 몸 옆의 세로 평면(앞뒤 방향)에서 도는 풍차 회전 */
	private static Quaternionf windmill(double yaw, double angle) {
		return Phantoms.facing(yaw).rotateY((float) (Math.PI / 2.0)).rotateZ((float) angle);
	}

	// ------------------------------------------------------------ 좌클릭: 쌍륜 회전 베기

	/** 몸 앞에서 양날낫이 세로로 한 바퀴 넘게 풍차처럼 돈다. 뒤따르는 창백한 잔상이 한 박자 늦게 같은 궤적을 그린다. */
	static void slash(ServerWorld world, PlayerEntity player, boolean dawn, int stacks) {
		Vec3d fwd = HarvestPhantoms.forward(player);
		Vec3d c = player.getPos().add(0.0, 1.25, 0.0).add(fwd.multiply(1.7));
		double yaw = player.getYaw();
		double dir = dawn ? -1.0 : 1.0;
		float size = 2.0F + Math.min(10, stacks) * 0.03F;
		for (int i = 0; i < 2; i++) {
			int lag = i * 2;
			knife(world, c, twirl(yaw, 0.0), size, 8, i == 1, g -> {
				g.pos = c;
				g.rot = twirl(yaw, dir * (-1.6 + Math.max(0, g.age - lag) * 0.95));
			});
		}
		arc(world, c.add(fwd.multiply(0.4)), fwd, 6.0F, 6, dawn ? -0.5F : 0.5F, dawn);
	}

	/** 윤회 회전타: 낫이 수평으로 누워 몸 둘레를 프로펠러처럼 휩쓴다. */
	static void echo(ServerWorld world, PlayerEntity player) {
		for (int i = 0; i < 2; i++) {
			double off = i * Math.PI / 2.0;
			knife(world, player.getPos(), propeller(0.0), 3.2F - i * 0.5F, 7, i == 1, g -> {
				g.pos = player.getPos().add(0.0, 1.1 + 0.25 * (off > 0 ? 1 : 0), 0.0);
				g.rot = propeller(off + g.age * 1.25);
			});
		}
		ring(world, player.getPos().add(0.0, 0.08, 0.0), 6.0F, 7, 0.6, g -> g.pos = player.getPos().add(0.0, 0.08, 0.0));
	}

	// ------------------------------------------------------------ 우클릭: 윤회 낫 투척

	/** 수평으로 맹렬히 회전하며 날아가는 양날낫. position 은 매 틱 서버가 갱신한다. */
	static Phantoms.Ghost thrown(ServerWorld world, Vec3d from, int life, java.util.function.Supplier<Vec3d> position) {
		return knife(world, from, new Quaternionf(), 2.6F, life, false, g -> {
			g.pos = position.get();
			g.rot = new Quaternionf().rotationY(g.age * 0.9F).rotateZ((float) (-Math.PI / 2.0));
		});
	}

	// ------------------------------------------------------------ Z 적월의 단절

	/** 대상 뒤에 양날낫 둘이 X 로 교차해 박히고 숨 쉬듯 커졌다 작아진다. 발밑에는 붉은 달 문양. */
	static void mark(ServerWorld world, LivingEntity target, int life) {
		for (int i = 0; i < 2; i++) {
			boolean pale = i == 1;
			double tilt = pale ? 0.785 : -0.785;
			knife(world, target.getPos(), new Quaternionf(), 3.0F, life, pale, g -> {
				if (!target.isAlive() || target.isRemoved()) {
					g.kill();
					return;
				}
				g.pos = target.getPos().add(0.0, target.getHeight() * 0.55, 0.0);
				g.rot = Phantoms.facing(target.getYaw() + 180.0).rotateZ((float) tilt);
				g.size = 3.0F * (1.0F + 0.08F * (float) Math.sin(g.age * 0.35));
			});
		}
		ring(world, target.getPos().add(0.0, 0.06, 0.0), 2.6F, life, -0.12, g -> {
			if (!target.isAlive() || target.isRemoved()) {
				g.kill();
				return;
			}
			g.pos = target.getPos().add(0.0, 0.06, 0.0);
		});
	}

	// ------------------------------------------------------------ X 월륜 질주

	/** 프로펠러처럼 누워 도는 양날낫이 달리는 몸을 감싸고 함께 돌진하며, 지나온 자리에 붉은 달 고리가 남는다. */
	static void step(ServerWorld world, PlayerEntity player, Vec3d dir, int index) {
		if (index == 1) {
			for (int i = 0; i < 2; i++) {
				double off = i * Math.PI / 2.0;
				knife(world, player.getPos(), propeller(0.0), 3.6F - i * 0.6F, RevolveConfig.STEP_TICKS + 2, i == 1, g -> {
					g.pos = player.getPos().add(0.0, 1.0 + 0.3 * (off > 0 ? 1 : 0), 0.0);
					g.rot = propeller(off + g.age * 1.4);
				});
			}
		}
		if (index % 3 == 0) {
			ring(world, player.getPos().add(0.0, 0.08, 0.0), 3.0F, 9, 0.5, null);
		}
	}

	// ------------------------------------------------------------ V 영혼의 소용돌이

	/** 거대한 두 겹의 프로펠러 낫이 서로 반대로 돌며 숨 쉬듯 커졌다 줄어든다(끌어당기고 밀어냄). 땅에는 문양 고리. */
	static void whirl(ServerWorld world, PlayerEntity player, double radius, int life) {
		for (int layer = 0; layer < 2; layer++) {
			double dir = layer == 0 ? 1.0 : -1.0;
			double height = layer == 0 ? 0.7 : 1.7;
			float base = (float) (radius * (layer == 0 ? 0.95 : 0.7));
			knife(world, player.getPos(), propeller(0.0), base, life, layer == 1, g -> {
				g.pos = player.getPos().add(0.0, height, 0.0);
				g.rot = propeller(dir * g.age * 0.55);
				g.size = base * (1.0F + 0.12F * (float) Math.sin(g.age * 0.6 * dir));
			});
		}
		ring(world, player.getPos().add(0.0, 0.08, 0.0), (float) (radius * 2.2), life, 0.25, g -> g.pos = player.getPos().add(0.0, 0.08, 0.0));
	}

	// ------------------------------------------------------------ G 쌍날의 심판

	/** 거대한 양날낫이 세로로 한 바퀴 반 굴러 떨어져 아래쪽 날이 땅에 꽂힌다. 날이 앞서 떨어지고, 바닥에 문양이 번진다. */
	static void rain(ServerWorld world, Vec3d center, double radius, int wave) {
		boolean pale = wave == 1;
		double yaw = RANDOM.nextDouble() * 360.0;
		double drop = 11.0;
		knife(world, center.add(0.0, drop, 0.0), twirl(yaw, 0.0), 7.5F, 9, pale, g -> {
			double t = ease(g.age / 6.0);
			g.pos = center.add(0.0, 7.0 + (drop - 7.0) * (1.0 - t), 0.0);
			g.rot = twirl(yaw, Math.PI * 2.0 * (1.0 - t));
		});
		if (wave == 0) {
			ring(world, center.add(0.0, 0.08, 0.0), (float) (radius * 2.3), 26, 0.1, null);
		}
	}

	// ------------------------------------------------------------ B 끝없는 윤회

	/** 몸 양옆에서 양날낫 둘이 풍차처럼 세로로 돌며 함께 공격한다. 윤회가 끝나면 사라진다. */
	static void orbit(ServerWorld world, PlayerEntity player, int life) {
		for (int i = 0; i < 2; i++) {
			double side = i == 0 ? 1.0 : -1.0;
			knife(world, player.getPos(), new Quaternionf(), 2.0F, life, i == 1, g -> {
				if (!RevolveSkills.trancing(player)) {
					g.kill();
					return;
				}
				Vec3d fwd = HarvestPhantoms.forward(player);
				Vec3d left = HarvestPhantoms.left(fwd);
				g.pos = player.getPos().add(0.0, 1.4 + 0.1 * Math.sin(g.age * 0.2 + side), 0.0).add(left.multiply(1.7 * side));
				g.rot = windmill(player.getYaw(), side * g.age * 0.45);
			});
		}
	}

	// ------------------------------------------------------------ F 월식

	/** 충전 중 둘레에서 양날낫이 스쳐 지나가는 일섬들(세로로 한 바퀴 휘두르고 사라짐). */
	static void flurry(ServerWorld world, Vec3d center, double radius, int tick) {
		for (int i = 0; i < 3; i++) {
			double a = RANDOM.nextDouble() * Math.PI * 2.0;
			double r = 2.0 + RANDOM.nextDouble() * (radius - 2.0);
			Vec3d at = center.add(Math.cos(a) * r, 0.9 + RANDOM.nextDouble() * 1.8, Math.sin(a) * r);
			double yaw = Math.toDegrees(a) + 90.0;
			double dir = RANDOM.nextBoolean() ? 1.0 : -1.0;
			knife(world, at, twirl(yaw, 0.0), 1.8F, 5, (tick + i) % 2 == 1, g -> {
				g.rot = twirl(yaw, dir * (-1.2 + g.age * 1.0));
			});
		}
	}

	/**
	 * 월식: 하늘에 붉은 달(고리)이 뜨고, 그 아래 거대한 양날낫 둘이 수평으로 누워 서로 반대로 도는 거대한 프로펠러가 된다.
	 * 충전 중에는 천천히, 낙하 때는 맹렬히 돈다. 취소할 수 있게 환영을 돌려준다.
	 */
	static Phantoms.Ghost[] finale(ServerWorld world, PlayerEntity player, Vec3d center, Vec3d fwd, int charge, int fall, int linger) {
		int total = charge + fall + linger;
		Phantoms.Ghost[] ghosts = new Phantoms.Ghost[4];
		ghosts[0] = ring(world, center.add(0.0, 0.08, 0.0), 2.0F, total, 0.07,
				g -> g.size = (float) (RevolveConfig.FLURRY_RADIUS * 2.4 * ease(g.age / (double) charge)));
		ghosts[1] = ring(world, center.add(0.0, 11.0, 0.0), 2.0F, total, -0.03,
				g -> g.size = 18.0F * Math.min(1.0F, g.age / 12.0F));
		for (int i = 0; i < 2; i++) {
			double dir = i == 0 ? 1.0 : -1.0;
			double[] spin = {0.0};
			ghosts[2 + i] = knife(world, center.add(0.0, 4.0, 0.0), propeller(0.0), 12.0F - i * 3.0F, total, i == 1, g -> {
				spin[0] += g.age < charge ? 0.18 : 0.6;
				g.rot = propeller(dir * spin[0]);
				g.pos = center.add(0.0, 4.0 + i0(dir) * 0.9 + 0.2 * Math.sin(g.age * 0.2), 0.0);
				g.size = (float) (dir > 0 ? 12.0 : 9.0) * Math.min(1.0F, 0.3F + g.age / (float) charge);
			});
		}
		return ghosts;
	}

	private static double i0(double dir) {
		return dir > 0 ? 0.0 : -1.0;
	}

	/** 내려 그은 자리에 거대한 원형 베기 자국이 남는다. */
	static void finaleImpact(ServerWorld world, Vec3d center, Vec3d fwd, double length) {
		Vec3d mid = center.add(0.0, 1.0, 0.0);
		arc(world, mid, fwd, 18.0F, 10, 0.9F, false);
		arc(world, mid, fwd, 18.0F, 10, -0.9F, true);
		ring(world, center.add(0.0, 0.1, 0.0), 22.0F, 12, 0.3, null);
	}
}
