package kr.fryingpan;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 만찬의 수확자의 반투명 3D 낫 환영. 진짜 대낫 모양의 모델을 월드에 띄우고 틱마다 움직인다.
 * 낫 모델은 자루가 위아래(+Y), 날이 오른쪽(+X)으로 뻗는다. {@link #orient} 로 두 방향을 정해 눕히고 세운다.
 * 붉은 낫이 앞장서고, 어두운 보랏빛 낫이 잔상으로 뒤따른다.
 */
final class HarvestPhantoms {
	// custom_model_data (items/banquet_harvester.json)
	static final int SCYTHE = 10;
	static final int WRAITH = 11;
	static final int ARC = 12;
	static final int REAPER = 13;
	static final int RING = 14;

	private HarvestPhantoms() {
	}

	/** shaft: 낫의 자루 끝(날이 달린 쪽) 방향, blade: 날이 뻗는 방향. 둘은 거의 수직이어야 한다. */
	static Quaternionf orient(Vec3d shaft, Vec3d blade) {
		Vector3f y = new Vector3f((float) shaft.x, (float) shaft.y, (float) shaft.z).normalize();
		Vector3f x = new Vector3f((float) blade.x, (float) blade.y, (float) blade.z);
		x.sub(new Vector3f(y).mul(x.dot(y)));
		if (x.lengthSquared() < 1.0E-6F) {
			x.set(1.0F, 0.0F, 0.0F).sub(new Vector3f(y).mul(y.x));
		}
		x.normalize();
		Vector3f z = new Vector3f(x).cross(y);
		return new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
	}

	/** 낫을 눕히지 않고 세운다: 자루 끝이 위를 향하고 살짝 d 쪽으로 기운다. */
	static Vec3d upright(Vec3d d) {
		return new Vec3d(0.0, 1.0, 0.0).add(d.multiply(0.25));
	}

	static Vec3d forward(PlayerEntity player) {
		return Vec3d.fromPolar(0.0F, player.getYaw());
	}

	static Vec3d left(Vec3d forward) {
		return new Vec3d(forward.z, 0.0, -forward.x);
	}

	/** 앞을 기준으로 deg 도 돌린 수평 방향. 양수는 왼쪽 */
	static Vec3d turn(Vec3d forward, double deg) {
		double a = Math.toRadians(deg);
		return forward.multiply(Math.cos(a)).add(left(forward).multiply(Math.sin(a)));
	}

	static Phantoms.Ghost scythe(ServerWorld world, Vec3d pos, Quaternionf rot, float size, int life, boolean wraith, Phantoms.Step step) {
		return Phantoms.spawn(world, FryingPanMod.BANQUET_HARVESTER, wraith ? WRAITH : SCYTHE, pos, rot, size, life, step);
	}

	static Phantoms.Ghost ring(ServerWorld world, Vec3d pos, float size, int life, double spin, Phantoms.Step follow) {
		Phantoms.Ghost ghost = Phantoms.spawn(world, FryingPanMod.BANQUET_HARVESTER, RING, pos, Phantoms.flat(), size, life, null);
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

	/** 초승달 모양 베기 자국을 눕혀 앞에 띄운다. roll 은 앞 방향 축으로 기울이는 각도(라디안) */
	static void arc(ServerWorld world, Vec3d center, Vec3d fwd, float size, int life, float roll, boolean wraith) {
		Quaternionf rot = new Quaternionf().rotateAxis(roll, (float) fwd.x, (float) fwd.y, (float) fwd.z).mul(orient(fwd, left(fwd)));
		Phantoms.spawn(world, FryingPanMod.BANQUET_HARVESTER, ARC, center, rot, size, life, null);
	}

	// ------------------------------------------------------------ 좌클릭: 수확의 대참격

	/** 낫이 부채꼴로 휩쓸고, 지나간 자리마다 환영 잔상이 차례로 남았다가 서서히 사라진다. 스택이 높을수록 잔상이 많아진다. */
	static void sweep(ServerWorld world, PlayerEntity player, boolean mirrored, int stacks) {
		Vec3d fwd = forward(player);
		Vec3d c = player.getPos().add(0.0, 1.25, 0.0);
		int count = 5 + stacks / 3;
		double from = mirrored ? 78.0 : -78.0;
		double to = -from;
		float size = 2.5F + Math.min(10, stacks) * 0.05F;
		for (int i = 0; i < count; i++) {
			double t = i / (double) (count - 1);
			double a = from + (to - from) * t;
			boolean lead = i == count - 1;
			Vec3d d = turn(fwd, a);
			Vec3d move = turn(fwd, a + (to > from ? 90.0 : -90.0));
			Vec3d at = c.add(d.multiply(lead ? 2.7 : 2.5)).add(0.0, 0.25 * Math.sin(t * Math.PI), 0.0);
			Quaternionf rot = orient(upright(d), move);
			float s = lead ? size * 1.12F : size;
			if (i == 0) {
				scythe(world, at, rot, s, 9, true, null);
			} else {
				LegendFx.later(world, i, () -> scythe(world, at, rot, s, 9, !lead, null));
			}
		}
		arc(world, c.add(fwd.multiply(2.6)).add(0.0, -0.1, 0.0), fwd, 8.5F, 6, mirrored ? -0.4F : 0.4F, false);
	}

	/** 날아가는 낫 자국(풍요의 역전 중 참격마다 앞으로 쏘아진다) */
	static void wave(ServerWorld world, PlayerEntity player, double length, boolean mirrored) {
		Vec3d fwd = forward(player);
		Vec3d start = player.getPos().add(0.0, 1.2, 0.0).add(fwd.multiply(1.5));
		float roll = mirrored ? -0.5F : 0.5F;
		Quaternionf rot = new Quaternionf().rotateAxis(roll, (float) fwd.x, (float) fwd.y, (float) fwd.z).mul(orient(fwd, left(fwd)));
		Phantoms.spawn(world, FryingPanMod.BANQUET_HARVESTER, ARC, start, rot, 6.0F, 8, g -> {
			g.pos = start.add(fwd.multiply(length * ease(g.age / 6.0)));
		});
	}

	// ------------------------------------------------------------ 우클릭: 영혼 낫질 회수

	/** 낫 서너 자루가 몸 둘레를 두 바퀴 돌며 적을 끌어당긴다. */
	static void spin(ServerWorld world, PlayerEntity player, int stacks) {
		int blades = 3 + (stacks >= 5 ? 1 : 0) + (stacks >= 9 ? 1 : 0);
		for (int i = 0; i < blades; i++) {
			double base = 360.0 * i / blades;
			scythe(world, player.getPos(), new Quaternionf(), 2.7F, 13, i % 2 == 1, g -> {
				double a = Math.toRadians(base + g.age * 62.0);
				Vec3d d = new Vec3d(Math.cos(a), 0.0, Math.sin(a));
				Vec3d move = new Vec3d(-Math.sin(a), 0.0, Math.cos(a));
				double r = 2.0 + 0.7 * ease(g.age / 5.0);
				g.pos = player.getPos().add(0.0, 1.2, 0.0).add(d.multiply(r));
				g.rot = orient(upright(d), move);
			});
		}
		ring(world, player.getPos().add(0.0, 0.08, 0.0), 6.4F, 13, 0.3, g -> g.pos = player.getPos().add(0.0, 0.08, 0.0));
	}

	// ------------------------------------------------------------ Z 수확의 표식

	/** 수확의 표식: 거대한 낫이 대상 곁의 땅에 날을 앞세워 내리꽂혀 묘비처럼 서 있고, 발밑에 문양이 깔린다. */
	static void mark(ServerWorld world, LivingEntity target, int life) {
		Vec3d side = left(Vec3d.fromPolar(0.0F, target.getYaw())).multiply(1.1);
		scythe(world, target.getPos(), new Quaternionf(), 2.6F, life, false, g -> {
			if (!target.isAlive() || target.isRemoved()) {
				g.kill();
				return;
			}
			double t = ease(g.age / 4.0);
			g.pos = target.getPos().add(side).add(0.0, 1.9 + 5.0 * (1.0 - t) + 0.05 * Math.sin(g.age * 0.2), 0.0);
			g.rot = orient(new Vec3d(0.0, 1.0, 0.0), Vec3d.fromPolar(0.0F, target.getYaw() + 90.0F));
		});
		ring(world, target.getPos().add(0.0, 0.06, 0.0), 1.9F, life, -0.12, g -> {
			if (!target.isAlive() || target.isRemoved()) {
				g.kill();
				return;
			}
			g.pos = target.getPos().add(0.0, 0.06, 0.0);
		});
	}

	// ------------------------------------------------------------ X 사신의 돌진 베기

	/** 돌진하는 길목마다 낫이 스치듯 베고 지나간 잔상 */
	static void blitz(ServerWorld world, PlayerEntity player, Vec3d dir, int index) {
		double side = index % 2 == 0 ? 1.0 : -1.0;
		Vec3d across = left(dir).multiply(side);
		Vec3d at = player.getPos().add(0.0, 1.1, 0.0).add(dir.multiply(2.0)).add(across.multiply(-0.5));
		Quaternionf rot = new Quaternionf().rotateAxis((float) (side * 0.5), (float) dir.x, (float) dir.y, (float) dir.z)
				.mul(orient(across, dir));
		scythe(world, at, rot, 2.7F, 9, index % 2 == 1, g -> g.pos = at.add(dir.multiply(g.age * 0.3)));
		arc(world, at.add(dir.multiply(0.6)), dir, 6.5F, 6, (float) (side * 0.6), false);
	}

	// ------------------------------------------------------------ V 영혼 수확 파동

	/** 낫이 사방으로 뻗어 나가며 돈다. 바깥 고리는 붉게, 안쪽 고리는 어두운 빛으로 거꾸로 돈다. */
	static void nova(ServerWorld world, PlayerEntity player, double radius, int count) {
		Vec3d c = player.getPos().add(0.0, 1.1, 0.0);
		for (int layer = 0; layer < 2; layer++) {
			int n = layer == 0 ? count : Math.max(4, count - 2);
			double reach = layer == 0 ? radius * 0.9 : radius * 0.55;
			double dir = layer == 0 ? 1.0 : -1.0;
			float size = layer == 0 ? 2.9F : 2.1F;
			for (int i = 0; i < n; i++) {
				double base = 360.0 * i / n + layer * 22.5;
				scythe(world, c, new Quaternionf(), size, 13, layer == 1, g -> {
					double a = Math.toRadians(base + dir * g.age * 22.0);
					Vec3d d = new Vec3d(Math.cos(a), 0.0, Math.sin(a));
					Vec3d move = d.crossProduct(new Vec3d(0.0, dir, 0.0)).multiply(-1.0);
					g.pos = c.add(d.multiply(reach * ease(g.age / 8.0)));
					g.rot = orient(upright(d), move);
				});
			}
		}
		ring(world, player.getPos().add(0.0, 0.08, 0.0), 2.0F, 13, 0.35, g -> g.size = (float) (radius * 2.3 * ease(g.age / 8.0)));
	}

	// ------------------------------------------------------------ G 기근의 족쇄

	/** 땅을 뚫고 솟아오른 낫들이 안쪽으로 몸을 숙여 우리처럼 에워싼다. */
	static void fetters(ServerWorld world, Vec3d center, double radius, int delay, int hold) {
		int n = 8;
		int life = delay + hold;
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2.0 * i / n + 0.2;
			Vec3d d = new Vec3d(Math.cos(a), 0.0, Math.sin(a));
			Vec3d inward = d.multiply(-1.0);
			Vec3d base = center.add(d.multiply(radius * 0.9));
			Quaternionf rot = orient(new Vec3d(0.0, 1.0, 0.0).add(inward.multiply(0.3)), inward);
			final int slot = i;
			LegendFx.later(world, i / 2, () -> scythe(world, base.add(0.0, -3.2, 0.0), rot, 3.2F, life, slot % 2 == 1, g -> {
				double t = Math.min(1.0, g.age / (double) delay);
				double rise = -3.2 + 5.0 * ease(t);
				if (g.age > g.life - 6) {
					rise -= (g.age - (g.life - 6)) * 0.8;
				} else if (t >= 1.0) {
					rise += 0.1 * Math.sin(g.age * 0.5 + slot);
				}
				g.pos = base.add(0.0, rise, 0.0);
			}));
		}
		ring(world, center.add(0.0, 0.08, 0.0), (float) (radius * 2.3), life, 0.05, null);
	}

	// ------------------------------------------------------------ B 풍요의 역전

	/** 몸 둘레를 느리게 도는 낫 셋. 역전이 끝나면 사라진다. */
	static void orbit(ServerWorld world, PlayerEntity player, int life) {
		for (int i = 0; i < 3; i++) {
			double base = Math.PI * 2.0 * i / 3.0;
			scythe(world, player.getPos(), new Quaternionf(), 1.6F, life, i == 1, g -> {
				if (!HarvestSkills.inverting(player)) {
					g.kill();
					return;
				}
				double a = base + g.age * 0.22;
				Vec3d d = new Vec3d(Math.cos(a), 0.0, Math.sin(a));
				Vec3d move = new Vec3d(-Math.sin(a), 0.0, Math.cos(a));
				g.pos = player.getPos().add(0.0, 1.15 + 0.25 * Math.sin(g.age * 0.12 + base), 0.0).add(d.multiply(1.9));
				g.rot = orient(new Vec3d(0.0, 1.0, 0.0).add(d.multiply(0.5)), move);
			});
		}
	}

	// ------------------------------------------------------------ F 최후의 추수

	/** 등 뒤에서 거대한 사신이 일어서고, 그가 쥔 초거대 낫이 허공으로 치켜졌다가 앞쪽 광역을 내려벤다. */
	static Phantoms.Ghost[] finale(ServerWorld world, PlayerEntity player, Vec3d center, Vec3d fwd, int charge, int fall, int hold) {
		int life = charge + fall + hold;
		Vec3d stand = center.subtract(fwd.multiply(3.4));
		Phantoms.Ghost reaper = Phantoms.spawn(world, FryingPanMod.BANQUET_HARVESTER, REAPER, stand.add(0.0, -7.0, 0.0),
				Phantoms.facing(player.getYaw()), 4.8F, life, g -> {
					double rise = ease(g.age / 14.0);
					g.pos = stand.add(0.0, -7.0 + 12.4 * rise + 0.15 * Math.sin(g.age * 0.25), 0.0);
				});
		Vec3d pivot = stand.add(fwd.multiply(2.4)).add(0.0, 5.2, 0.0);
		Vec3d side = left(fwd);
		float size = 10.0F;
		double offset = 1.75 * size * 0.18;
		Phantoms.Ghost scythe = scythe(world, pivot, new Quaternionf(), size, life, false, g -> {
			double theta;
			if (g.age < charge) {
				theta = -25.0 - 12.0 * ease(g.age / (double) charge) + 1.5 * Math.sin(g.age * 0.7);
			} else {
				double t = Math.min(1.0, (g.age - charge) / (double) fall);
				theta = -37.0 + 135.0 * t * t;
			}
			double rad = Math.toRadians(theta);
			Vec3d shaft = fwd.multiply(Math.sin(rad)).add(0.0, Math.cos(rad), 0.0);
			double lift = ease(g.age / 12.0);
			g.pos = pivot.add(0.0, -6.0 * (1.0 - lift), 0.0).add(shaft.multiply(offset));
			// 날(자루와 수직, 내려치는 평면 안)이 앞서 가도록: 옆면이 아니라 날로 베고 떨어진다.
			Vec3d bladeDir = fwd.multiply(Math.cos(rad)).add(0.0, -Math.sin(rad), 0.0);
			g.rot = orient(shaft, bladeDir);
			if (g.age >= charge && g.age < charge + fall && g.age % 2 == 0) {
				Vec3d at = g.pos;
				Quaternionf rot = new Quaternionf(g.rot);
				scythe(world, at, rot, size * 0.96F, 5, true, null);
			}
		});
		return new Phantoms.Ghost[] {reaper, scythe};
	}

	/** 내려찍은 자리에서 퍼지는 베기 자국 (초승달과 땅 문양) */
	static void finaleImpact(ServerWorld world, Vec3d center, Vec3d fwd, double length) {
		for (int i = 0; i < 3; i++) {
			double d = length * (0.3 + 0.3 * i);
			Vec3d at = center.add(fwd.multiply(d)).add(0.0, 0.6 + 0.2 * i, 0.0);
			float size = 9.0F + 3.0F * i;
			LegendFx.later(world, i * 2, () -> arc(world, at, fwd, size, 8, 0.0F, true));
		}
		ring(world, center.add(fwd.multiply(length * 0.5)).add(0.0, 0.1, 0.0), (float) (length * 1.6), 14, 0.1, null);
	}
}
