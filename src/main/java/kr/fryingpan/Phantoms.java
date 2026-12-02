package kr.fryingpan;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 전설 무기의 반투명 3D 환영(접시, 시계, 거대 칼날). 월드에 아이템 디스플레이를 띄우고
 * 틱마다 위치·회전·크기를 갱신한다. 나타날 때와 사라질 때는 크기가 부드럽게 변한다.
 */
final class Phantoms {
	/** 아이템의 custom_model_data 값 (items/*.json 의 범위 분기) */
	static final int A = 10;
	static final int B = 11;
	static final int C = 12;
	static final int D = 13;

	static final String TAG = "fryingpan_phantom";

	interface Step {
		void run(Ghost ghost);
	}

	static final class Ghost {
		DisplayEntity.ItemDisplayEntity prop;
		Vec3d pos = Vec3d.ZERO;
		Quaternionf rot = new Quaternionf();
		float size = 1.0F;
		int age;
		int life;
		Step step;

		/** 다음 틱에 사라지게 한다. */
		void kill() {
			life = Math.min(life, age + 3);
		}

		boolean dead() {
			return prop == null || prop.isRemoved() || age > life;
		}
	}

	private static final List<Ghost> ALL = new ArrayList<>();

	private Phantoms() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Phantoms::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clear());
	}

	static void clear() {
		ALL.forEach(ghost -> {
			if (ghost.prop != null) {
				GiantPins.remove(ghost.prop);
			}
		});
		ALL.clear();
	}

	static int count() {
		return ALL.size();
	}

	static ItemStack stack(Item item, int model) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of((float) model), List.of(), List.of(), List.of()));
		return stack;
	}

	static Quaternionf facing(double yawDegrees) {
		return new Quaternionf().rotationY((float) (-yawDegrees * MathHelper.RADIANS_PER_DEGREE));
	}

	/** 눈금판과 돌아가는 시곗바늘 한 쌍. turns 가 음수면 거꾸로 돈다. follow 가 있으면 매 틱 그 자리로 따라간다. */
	static Ghost[] clock(ServerWorld world, Vec3d center, Quaternionf base, float size, int life, double turns,
			java.util.function.Supplier<Vec3d> follow) {
		Item item = FryingPanMod.HOURGLASS_RUIN;
		Ghost face = spawn(world, item, A, center, new Quaternionf(base), size, life, null);
		Ghost hand = spawn(world, item, B, center, new Quaternionf(base), size, life, null);
		face.step = ghost -> {
			if (follow != null) {
				ghost.pos = follow.get();
			}
		};
		hand.step = ghost -> {
			if (follow != null) {
				ghost.pos = follow.get();
			}
			double t = Math.min(1.0, ghost.age / (double) Math.max(1, ghost.life));
			double eased = 1.0 - Math.pow(1.0 - t, 3.0);
			ghost.rot = new Quaternionf(base).rotateZ((float) (-turns * Math.PI * 2.0 * eased));
		};
		return new Ghost[] {face, hand};
	}

	/** 땅에 눕힌 시계의 기준 회전 */
	static Quaternionf flat() {
		return new Quaternionf().rotationX((float) (-Math.PI / 2.0));
	}

	/** 거대한 식칼이 위에서 떨어져 칼날 끝이 spot 에 꽂힌다. fall 틱 동안 떨어지고 linger 틱 동안 박혀 있다. */
	static Ghost chop(ServerWorld world, Vec3d spot, float size, int fall, int linger, boolean soul, double yawDegrees) {
		double tipOffset = 0.44 * size;
		Quaternionf base = new Quaternionf().rotationY((float) Math.toRadians(-yawDegrees)).rotateZ((float) Math.PI);
		return spawn(world, FryingPanMod.PURGATORY_CLEAVER, soul ? B : A, spot.add(0.0, tipOffset + 9.0, 0.0), base, size, fall + linger, ghost -> {
			double t = Math.min(1.0, ghost.age / (double) Math.max(1, fall));
			ghost.pos = spot.add(0.0, tipOffset + 9.0 * (1.0 - t * t), 0.0);
		});
	}

	/** 식칼이 origin 둘레의 수평 호를 따라 fromDeg 에서 toDeg 로 휩쓴다. 칼날 끝이 바깥을 향한다. */
	static Ghost sweep(ServerWorld world, Vec3d origin, Vec3d dir, double reach, double fromDeg, double toDeg, float size, int life,
			boolean soul, double tilt) {
		Ghost ghost = spawn(world, FryingPanMod.PURGATORY_CLEAVER, soul ? B : A, origin, new Quaternionf(), size, life, null);
		ghost.step = g -> {
			double t = Math.min(1.0, g.age / (double) Math.max(1, life));
			double eased = t * t * (3.0 - 2.0 * t);
			double a = Math.toRadians(fromDeg + (toDeg - fromDeg) * eased);
			Vec3d d = new Vec3d(dir.x * Math.cos(a) - dir.z * Math.sin(a), tilt * 0.3, dir.x * Math.sin(a) + dir.z * Math.cos(a)).normalize();
			g.pos = origin.add(d.multiply(reach));
			g.rot = new Quaternionf().rotationTo(new org.joml.Vector3f(0.0F, 1.0F, 0.0F),
					new org.joml.Vector3f((float) d.x, (float) d.y, (float) d.z)).rotateY((float) (Math.PI / 2.0));
		};
		return ghost;
	}

	/** 식칼이 정해진 방향을 가리킨 채 pos 에 잠깐 떠 있다. */
	static Ghost pointing(ServerWorld world, Vec3d pos, Vec3d dir, float size, int life, boolean soul) {
		Quaternionf aim = new Quaternionf().rotationTo(new org.joml.Vector3f(0.0F, 1.0F, 0.0F),
				new org.joml.Vector3f((float) dir.x, (float) dir.y, (float) dir.z)).rotateY((float) (Math.PI / 2.0));
		return spawn(world, FryingPanMod.PURGATORY_CLEAVER, soul ? B : A, pos, aim, size, life, null);
	}

	static Ghost spawn(ServerWorld world, Item item, int model, Vec3d pos, Quaternionf rot, float size, int life, Step step) {
		Ghost ghost = new Ghost();
		ghost.pos = pos;
		ghost.rot = rot;
		ghost.size = size;
		ghost.life = life;
		ghost.step = step;
		ghost.prop = GiantPins.spawnProp(world, pos, 0.0F, stack(item, model), 0.01F);
		ghost.prop.addCommandTag(TAG);
		ALL.add(ghost);
		return ghost;
	}

	private static float ease(Ghost ghost) {
		float in = Math.min(1.0F, (ghost.age + 1) / 3.0F);
		float out = Math.min(1.0F, Math.max(0.0F, (ghost.life - ghost.age + 1) / 3.0F));
		return Math.min(in, out);
	}

	private static void tick(MinecraftServer server) {
		for (Ghost ghost : List.copyOf(ALL)) {
			if (ghost.dead()) {
				ALL.remove(ghost);
				if (ghost.prop != null) {
					GiantPins.remove(ghost.prop);
				}
				continue;
			}
			ghost.age++;
			if (ghost.step != null) {
				ghost.step.run(ghost);
			}
			ghost.prop.setPosition(ghost.pos.x, ghost.pos.y, ghost.pos.z);
			GiantPins.pose(ghost.prop, ghost.rot, Math.max(0.01F, ghost.size * ease(ghost)));
		}
	}
}
