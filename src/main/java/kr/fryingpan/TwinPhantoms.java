package kr.fryingpan;

import java.util.Random;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 만찬의 쌍카빙의 반투명 3D 쌍검 환영. 밤의 절단기(보랏빛 칠흑)와 새벽의 절단기(청백색)를 월드에 띄워 움직인다.
 * 칼 모델은 끝이 위(+Y), 납작한 면이 앞뒤(±Z)이다. {@link HarvestPhantoms#orient} 로 끝 방향과 폭 방향을 정한다.
 */
final class TwinPhantoms {
	// custom_model_data (items/twin_carvers.json)
	static final int NIGHT = 10;
	static final int DAWN = 11;
	static final int ARC_NIGHT = 12;
	static final int ARC_DAWN = 13;
	static final int RING = 14;

	private static final Random RANDOM = new Random();

	private TwinPhantoms() {
	}

	static Phantoms.Ghost knife(ServerWorld world, Vec3d pos, Quaternionf rot, float size, int life, boolean dawn, Phantoms.Step step) {
		return Phantoms.spawn(world, FryingPanMod.TWIN_CARVERS, dawn ? DAWN : NIGHT, pos, rot, size, life, step);
	}

	static Phantoms.Ghost ring(ServerWorld world, Vec3d pos, float size, int life, double spin, Phantoms.Step follow) {
		Phantoms.Ghost ghost = Phantoms.spawn(world, FryingPanMod.TWIN_CARVERS, RING, pos, Phantoms.flat(), size, life, null);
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
		Phantoms.spawn(world, FryingPanMod.TWIN_CARVERS, dawn ? ARC_DAWN : ARC_NIGHT, center, rot, size, life, null);
	}

	// ------------------------------------------------------------ 좌클릭: 쌍날 연속 카빙

	/** 한 자루가 부채꼴로 휩쓸고, 지나간 자리에 같은 색 잔상이 차례로 남는다. 뒤따르는 반대 색 잔상이 교차감을 준다. */
	static void slash(ServerWorld world, PlayerEntity player, boolean dawn, int stacks) {
		Vec3d fwd = HarvestPhantoms.forward(player);
		Vec3d c = player.getPos().add(0.0, 1.2, 0.0);
		int count = 5 + stacks / 4;
		double from = dawn ? 74.0 : -74.0;
		double to = -from;
		float size = 1.9F + Math.min(10, stacks) * 0.03F;
		for (int i = 0; i < count; i++) {
			double t = i / (double) (count - 1);
			double a = from + (to - from) * t;
			boolean lead = i == count - 1;
			Vec3d d = HarvestPhantoms.turn(fwd, a);
			Vec3d move = HarvestPhantoms.turn(fwd, a + (to > from ? 90.0 : -90.0));
			Vec3d at = c.add(d.multiply(2.1)).add(0.0, 0.2 * Math.sin(t * Math.PI), 0.0);
			Quaternionf rot = aim(d, move);
			boolean other = !lead && i % 2 == 1; // 홀수 잔상은 반대 칼의 색
			float s = lead ? size * 1.1F : size;
			if (i == 0) {
				knife(world, at, rot, s, 8, dawn != other, null);
			} else {
				LegendFx.later(world, i, () -> knife(world, at, rot, s, 8, dawn != other, null));
			}
		}
		arc(world, c.add(fwd.multiply(2.2)).add(0.0, -0.1, 0.0), fwd, 7.0F, 6, dawn ? -0.4F : 0.4F, dawn);
	}

	/** 쌍검 환영이 교차 연타: 두 칼이 X 로 엇갈려 앞으로 쓸고 지나간다. */
	static void echo(ServerWorld world, PlayerEntity player) {
		Vec3d fwd = HarvestPhantoms.forward(player);
		Vec3d across = HarvestPhantoms.left(fwd);
		Vec3d c = player.getPos().add(0.0, 1.3, 0.0).add(fwd.multiply(2.3));
		for (int i = 0; i < 2; i++) {
			boolean dawn = i == 1;
			double side = dawn ? 1.0 : -1.0;
			Vec3d tip = across.multiply(-side * 0.7).add(0.0, -0.7, 0.0).normalize();
			Vec3d start = c.add(across.multiply(side * 1.5)).add(0.0, 1.0, 0.0);
			Quaternionf rot = aim(tip, fwd);
			knife(world, start, rot, 2.1F, 8, dawn, g -> g.pos = start.add(tip.multiply(2.6 * ease(g.age / 6.0))));
		}
		arc(world, c, fwd, 8.0F, 7, 0.9F, false);
		arc(world, c, fwd, 8.0F, 7, -0.9F, true);
	}

	// ------------------------------------------------------------ 우클릭: 밤과 새벽의 교차 일섬

	/** 양손의 칼이 크게 X 자로 교차해 베고, 교차점에 X 환영이 남는다. */
	static void cross(ServerWorld world, PlayerEntity player, double dist, float size, int life) {
		Vec3d fwd = HarvestPhantoms.forward(player);
		Vec3d across = HarvestPhantoms.left(fwd);
		Vec3d c = player.getPos().add(0.0, 1.3, 0.0).add(fwd.multiply(dist));
		for (int i = 0; i < 2; i++) {
			boolean dawn = i == 1;
			double side = dawn ? 1.0 : -1.0;
			Vec3d tip = across.multiply(-side * 0.72).add(0.0, -0.7, 0.0).normalize();
			Vec3d start = c.subtract(tip.multiply(2.0 * size));
			Quaternionf rot = aim(tip, fwd);
			knife(world, start, rot, size, life, dawn, g -> g.pos = start.add(tip.multiply(4.0 * size * ease(g.age / (life * 0.55)))));
			arc(world, c, fwd, size * 3.4F, life, (float) (side * 0.9), dawn);
		}
	}

	// ------------------------------------------------------------ Z 자정의 틈새 표식

	/** 대상의 급소를 X 로 가로지른 작은 쌍검이 천천히 돌고, 발밑에 문양이 깔린다. */
	static void mark(ServerWorld world, LivingEntity target, int life) {
		for (int i = 0; i < 2; i++) {
			boolean dawn = i == 1;
			double tilt = dawn ? 0.8 : -0.8;
			knife(world, target.getPos(), new Quaternionf(), 0.9F, life, dawn, g -> {
				if (!target.isAlive() || target.isRemoved()) {
					g.kill();
					return;
				}
				g.pos = target.getPos().add(0.0, target.getHeight() * 0.62, 0.0);
				g.rot = new Quaternionf().rotationY(g.age * 0.12F).rotateZ((float) tilt);
			});
		}
		ring(world, target.getPos().add(0.0, 0.06, 0.0), 1.8F, life, -0.1, g -> {
			if (!target.isAlive() || target.isRemoved()) {
				g.kill();
				return;
			}
			g.pos = target.getPos().add(0.0, 0.06, 0.0);
		});
	}

	// ------------------------------------------------------------ X 여명의 그림자 순보

	/** 달리는 길목마다 쌍검이 스치듯 베고 지나간 잔상 */
	static void step(ServerWorld world, PlayerEntity player, Vec3d dir, int index) {
		Vec3d across = HarvestPhantoms.left(dir);
		Vec3d base = player.getPos().add(0.0, 1.1, 0.0).add(dir.multiply(1.6));
		for (int i = 0; i < 2; i++) {
			boolean dawn = i == 1;
			double side = dawn ? 1.0 : -1.0;
			Vec3d at = base.add(across.multiply(side * 0.7));
			Quaternionf rot = aim(across.multiply(-side).add(dir.multiply(0.6)).normalize(), new Vec3d(0.0, 1.0, 0.0));
			knife(world, at, rot, 2.0F, 7, dawn, g -> g.pos = at.add(dir.multiply(g.age * 0.4)));
		}
		if (index % 2 == 0) {
			arc(world, base, dir, 6.0F, 5, (float) (index % 4 == 0 ? 0.5 : -0.5), index % 4 != 0);
		}
	}

	// ------------------------------------------------------------ V 쌍날 칼날 폭풍

	/** 쌍검 여덟 자루가 고리를 이루어 고속으로 돈다. 바깥 고리는 어둡게, 안쪽 고리는 밝게 거꾸로 돈다. */
	static void whirl(ServerWorld world, PlayerEntity player, double radius, int life) {
		for (int layer = 0; layer < 2; layer++) {
			int n = layer == 0 ? 6 : 4;
			double dir = layer == 0 ? 1.0 : -1.0;
			double reach = layer == 0 ? radius * 0.62 : radius * 0.36;
			for (int i = 0; i < n; i++) {
				double base = 360.0 * i / n + layer * 30.0;
				knife(world, player.getPos(), new Quaternionf(), layer == 0 ? 2.1F : 1.6F, life, layer == 1, g -> {
					double a = Math.toRadians(base + dir * g.age * 34.0);
					Vec3d d = new Vec3d(Math.cos(a), 0.0, Math.sin(a));
					Vec3d tangent = new Vec3d(-Math.sin(a) * dir, 0.0, Math.cos(a) * dir);
					g.pos = player.getPos().add(0.0, 1.0 + 0.15 * Math.sin(g.age * 0.3 + base), 0.0).add(d.multiply(reach * ease(g.age / 5.0)));
					g.rot = aim(tangent, new Vec3d(0.0, 1.0, 0.0));
				});
			}
		}
		ring(world, player.getPos().add(0.0, 0.08, 0.0), (float) (radius * 2.2), life, 0.25, g -> g.pos = player.getPos().add(0.0, 0.08, 0.0));
	}

	// ------------------------------------------------------------ G 새벽의 검우 강하

	/** 상공에서 쌍검이 수직으로 꽂힌다. 한 번에 열여섯 자루가 차례로 내려오고 바닥에 문양이 깔린다. */
	static void rain(ServerWorld world, Vec3d center, double radius, int wave) {
		for (int i = 0; i < 16; i++) {
			double a = RANDOM.nextDouble() * Math.PI * 2.0;
			double r = Math.sqrt(RANDOM.nextDouble()) * radius;
			Vec3d ground = center.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
			boolean dawn = i % 2 == 1;
			int delay = i % 8;
			double drop = 8.0 + RANDOM.nextDouble() * 3.0;
			LegendFx.later(world, delay / 2, () -> knife(world, ground.add(0.0, drop, 0.0),
					aim(new Vec3d(0.0, -1.0, 0.0), new Vec3d(1.0, 0.0, 0.0)), 2.0F, 8, dawn,
					g -> g.pos = ground.add(0.0, 1.3 + (drop - 1.3) * (1.0 - ease(g.age / 4.0)), 0.0)));
		}
		if (wave == 0) {
			ring(world, center.add(0.0, 0.08, 0.0), (float) (radius * 2.3), 26, 0.1, null);
		}
	}

	// ------------------------------------------------------------ B 무아의 연회 각성

	/** 양옆에 쌍검 환영이 궤도를 돌며 함께 공격한다. 각성이 끝나면 사라진다. */
	static void orbit(ServerWorld world, PlayerEntity player, int life) {
		for (int i = 0; i < 2; i++) {
			boolean dawn = i == 1;
			double base = dawn ? 180.0 : 0.0;
			knife(world, player.getPos(), new Quaternionf(), 1.7F, life, dawn, g -> {
				if (!TwinSkills.trancing(player)) {
					g.kill();
					return;
				}
				double a = Math.toRadians(base + g.age * 9.0);
				Vec3d d = new Vec3d(Math.cos(a), 0.0, Math.sin(a));
				g.pos = player.getPos().add(0.0, 1.5 + 0.2 * Math.sin(g.age * 0.2 + base), 0.0).add(d.multiply(1.3));
				g.rot = aim(new Vec3d(-Math.sin(a), 0.35, Math.cos(a)).normalize(), new Vec3d(0.0, 1.0, 0.0));
			});
		}
	}

	// ------------------------------------------------------------ F 종막의 카빙

	/** 충전 중 둘레에서 쌍검이 날카롭게 교차해 지나간다. */
	static void flurry(ServerWorld world, Vec3d center, double radius, int tick) {
		for (int i = 0; i < 3; i++) {
			boolean dawn = (tick + i) % 2 == 1;
			double a = RANDOM.nextDouble() * Math.PI * 2.0;
			double r = 2.0 + RANDOM.nextDouble() * (radius - 2.0);
			Vec3d at = center.add(Math.cos(a) * r, 0.6 + RANDOM.nextDouble() * 2.4, Math.sin(a) * r);
			Vec3d dir = new Vec3d(RANDOM.nextDouble() - 0.5, RANDOM.nextDouble() - 0.5, RANDOM.nextDouble() - 0.5).normalize();
			Vec3d move = dir.crossProduct(new Vec3d(0.0, 1.0, 0.0));
			if (move.lengthSquared() < 1.0E-4) {
				move = new Vec3d(1.0, 0.0, 0.0);
			}
			Vec3d travel = dir.multiply(1.6);
			Vec3d bladeSide = move;
			knife(world, at.subtract(travel), aim(dir, bladeSide), 1.9F, 5, dawn, g -> g.pos = at.subtract(travel).add(travel.multiply(2.0 * ease(g.age / 4.0))));
		}
	}

	/**
	 * 종막: 발밑에 거대한 문양이 돌고, 밤과 새벽의 거대한 칼이 위에서 X 자로 내려 그어진다.
	 * 칼은 충전하는 동안 위에서 기다리다 낙하 때 교차점으로 떨어진다. 취소할 수 있게 환영을 돌려준다.
	 */
	static Phantoms.Ghost[] finale(ServerWorld world, PlayerEntity player, Vec3d center, Vec3d fwd, int charge, int fall, int linger) {
		Vec3d across = HarvestPhantoms.left(fwd);
		Vec3d cross = center.add(fwd.multiply(5.0)).add(0.0, 3.6, 0.0);
		Phantoms.Ghost[] ghosts = new Phantoms.Ghost[3];
		int total = charge + fall + linger;
		ghosts[0] = ring(world, center.add(0.0, 0.08, 0.0), 2.0F, total, 0.07,
				g -> g.size = (float) (TwinConfig.FLURRY_RADIUS * 2.4 * ease(g.age / (double) charge)));
		for (int i = 0; i < 2; i++) {
			boolean dawn = i == 1;
			double side = dawn ? 1.0 : -1.0;
			Vec3d tip = across.multiply(-side * 0.72).add(0.0, -0.7, 0.0).normalize();
			Vec3d hold = cross.subtract(tip.multiply(8.0)); // 위에서 기다리는 자리
			Vec3d top = hold.add(0.0, 3.0, 0.0);
			Quaternionf rot = aim(tip, fwd);
			ghosts[i + 1] = knife(world, top, rot, 9.0F, total, dawn, g -> {
				if (g.age < charge) {
					g.pos = top.add(0.0, 0.3 * Math.sin(g.age * 0.25 + side), 0.0);
				} else {
					double t = Math.min(1.0, (g.age - charge) / (double) fall);
					g.pos = hold.add(tip.multiply(8.0 * ease(t)));
				}
				g.size = 9.0F * Math.min(1.0F, 0.25F + g.age / (float) charge);
			});
		}
		return ghosts;
	}

	/** 내려 그은 자리에 거대한 X 자국이 남는다. */
	static void finaleImpact(ServerWorld world, Vec3d center, Vec3d fwd, double length) {
		Vec3d mid = center.add(fwd.multiply(length * 0.5)).add(0.0, 1.0, 0.0);
		arc(world, mid, fwd, 18.0F, 10, 0.9F, false);
		arc(world, mid, fwd, 18.0F, 10, -0.9F, true);
	}
}
