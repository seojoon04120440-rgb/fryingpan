package kr.fryingpan;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/**
 * 전설 무기 공용 연출 도구: 퍼지는 고리, 하늘로 솟는 기둥, 소용돌이, 초승달 참격 호, 빛줄기, 폭발.
 * 피해와는 상관없이 보이는 것만 만든다. 파티클은 한 번에 너무 많이 보내지 않도록 점 수를 아낀다.
 */
public final class LegendFx {
	private record Task(ServerWorld world, int at, Runnable run) {
	}

	private static final List<Task> TASKS = new ArrayList<>();

	private LegendFx() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(LegendFx::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> TASKS.clear());
	}

	private static void tick(MinecraftServer server) {
		if (TASKS.isEmpty()) {
			return;
		}
		int now = server.getTicks();
		for (Task task : List.copyOf(TASKS)) {
			if (task.world.getServer() != server) {
				TASKS.remove(task);
			} else if (now >= task.at) {
				TASKS.remove(task);
				task.run.run();
			}
		}
	}

	/** 몇 틱 뒤에 실행 */
	static void later(ServerWorld world, int ticks, Runnable run) {
		TASKS.add(new Task(world, world.getServer().getTicks() + ticks, run));
	}

	/** 남은 연출을 모두 지운다. (시험이 끝날 때) */
	public static void clear() {
		TASKS.clear();
	}

	public static int pending() {
		return TASKS.size();
	}

	/** 땅 위의 고리 */
	static void ring(ServerWorld world, Vec3d c, double radius, int points, double y, ParticleEffect effect) {
		for (int i = 0; i < points; i++) {
			double a = Math.PI * 2.0 * i / points;
			world.spawnParticles(effect, c.x + Math.cos(a) * radius, c.y + y, c.z + Math.sin(a) * radius, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	/** 바깥으로 퍼져 나가는 충격파 고리. 여러 틱에 걸쳐 커진다. */
	static void shockwave(ServerWorld world, Vec3d c, double maxRadius, int ticks, double y, ParticleEffect main, ParticleEffect edge) {
		for (int i = 1; i <= ticks; i++) {
			double radius = maxRadius * i / ticks;
			int points = (int) Math.min(48, 10 + radius * 5);
			Runnable step = () -> {
				ring(world, c, radius, points, y, main);
				ring(world, c, radius * 0.92, points / 2, y + 0.15, edge);
			};
			if (i == 1) {
				step.run();
			} else {
				later(world, i - 1, step);
			}
		}
	}

	/** 땅에서 하늘로 솟는 기둥 */
	static void pillar(ServerWorld world, Vec3d base, double height, double width, ParticleEffect main, ParticleEffect spark) {
		for (double h = 0.0; h <= height; h += 0.8) {
			world.spawnParticles(main, base.x, base.y + h, base.z, 3, width, 0.15, width, 0.02);
			if (h % 1.6 < 0.8) {
				world.spawnParticles(spark, base.x, base.y + h, base.z, 1, width * 1.5, 0.1, width * 1.5, 0.05);
			}
		}
	}

	/** 감아 오르는 소용돌이 */
	static void spiral(ServerWorld world, Vec3d base, double radius, double height, double turns, ParticleEffect effect) {
		int points = (int) (height * 6);
		for (int i = 0; i < points; i++) {
			double t = i / (double) points;
			double a = Math.PI * 2.0 * turns * t;
			double r = radius * (1.0 - 0.4 * t);
			world.spawnParticles(effect, base.x + Math.cos(a) * r, base.y + height * t, base.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
			world.spawnParticles(effect, base.x + Math.cos(a + Math.PI) * r, base.y + height * t, base.z + Math.sin(a + Math.PI) * r, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	/** 사방으로 터지는 폭발 (방향 파티클) */
	static void burst(ServerWorld world, Vec3d at, int count, double speed, ParticleEffect effect) {
		for (int i = 0; i < count; i++) {
			double a = world.random.nextDouble() * Math.PI * 2.0;
			double up = world.random.nextDouble() * 2.0 - 0.6;
			double flat = Math.sqrt(Math.max(0.0, 1.0 - Math.min(1.0, up * up * 0.25)));
			world.spawnParticles(effect, at.x, at.y, at.z, 0, Math.cos(a) * flat, up * 0.5, Math.sin(a) * flat, speed);
		}
	}

	/** 초승달 모양 참격 호. 앞(dir) 방향을 기준으로 from~to 도(왼쪽 −, 오른쪽 +)를 지난다. */
	static void crescent(ServerWorld world, Vec3d origin, Vec3d dir, double radius, double fromDeg, double toDeg, double tilt,
			int points, ParticleEffect main, ParticleEffect edge) {
		double base = Math.atan2(dir.z, dir.x);
		for (int i = 0; i <= points; i++) {
			double t = i / (double) points;
			double a = base + Math.toRadians(fromDeg + (toDeg - fromDeg) * t);
			double lift = Math.sin(t * Math.PI) * 0.35 + tilt * (t - 0.5);
			double thick = Math.sin(t * Math.PI);
			double x = origin.x + Math.cos(a) * radius;
			double z = origin.z + Math.sin(a) * radius;
			world.spawnParticles(main, x, origin.y + lift, z, 1, 0.04, 0.04, 0.04, 0.0);
			if (thick > 0.35) {
				world.spawnParticles(edge, origin.x + Math.cos(a) * (radius + 0.45 * thick), origin.y + lift - 0.1, origin.z + Math.sin(a) * (radius + 0.45 * thick),
						1, 0.03, 0.03, 0.03, 0.0);
			}
		}
	}

	/** 두 점 사이의 빛줄기 */
	static void beam(ServerWorld world, Vec3d from, Vec3d to, double step, ParticleEffect effect) {
		Vec3d way = to.subtract(from);
		double length = way.length();
		if (length < 0.05) {
			return;
		}
		Vec3d dir = way.multiply(1.0 / length);
		for (double d = 0.0; d <= length; d += step) {
			Vec3d at = from.add(dir.multiply(d));
			world.spawnParticles(effect, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	/** 번개처럼 꺾이는 줄 */
	static void jagged(ServerWorld world, Vec3d from, Vec3d to, double jitter, ParticleEffect effect) {
		Vec3d way = to.subtract(from);
		int segments = Math.max(2, (int) (way.length() / 0.9));
		Vec3d last = from;
		for (int i = 1; i <= segments; i++) {
			Vec3d next = from.add(way.multiply(i / (double) segments));
			if (i < segments) {
				next = next.add((world.random.nextDouble() - 0.5) * jitter, (world.random.nextDouble() - 0.5) * jitter,
						(world.random.nextDouble() - 0.5) * jitter);
			}
			beam(world, last, next, 0.35, effect);
			last = next;
		}
	}

	/** 쿵 하고 누르는 소리를 겹쳐서 낸다. */
	static void slam(ServerWorld world, Vec3d at, float power) {
		ShearSkills.play(world, at, net.minecraft.sound.SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.2F * power, 0.55F);
		ShearSkills.play(world, at, net.minecraft.sound.SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, 1.0F * power, 0.5F);
		ShearSkills.play(world, at, net.minecraft.sound.SoundEvents.BLOCK_ANVIL_LAND, 0.9F * power, 0.45F);
	}
}
