package kr.soundwave;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import kr.soundwave.mixin.DisplayEntityAccessor;
import kr.soundwave.mixin.ItemDisplayEntityAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 하얀 음파 구슬(순백 공명 구체)과 얇게 퍼지는 충격파 고리. 월드에 빛나는 아이템 디스플레이를 띄우고
 * 틱마다 크기를 바꿔 부풀었다가 터지게 한다. 모든 플레이어에게 보인다.
 */
public final class WaveFx {
	public static final int ORB = 0;
	public static final int RING = 1;
	public static final String TAG = "soundwave_fx";
	/** 모델 크기 1 일 때의 지름 (블록): wave_orb 는 13칸, wave_ring 은 15.5칸 */
	private static final float ORB_SIZE = 13.0F / 16.0F;
	private static final float RING_SIZE = 15.5F / 16.0F;
	/** 한 번에 떠 있는 연출의 최대 개수: 넘으면 새 연출은 보이지 않는 빈 연출로 (여럿이 궁극기를 겹쳐 써도 서버·화면이 버티게) */
	static final int MAX_LIVE = 320;
	static final ParticleEffect WHITE = new DustParticleEffect(0xFFFFFF, 1.6F);
	static final ParticleEffect PALE = new DustParticleEffect(0xE8F4FF, 1.0F);

	public interface Step {
		void run(Fx fx);
	}

	public static final class Fx {
		DisplayEntity.ItemDisplayEntity prop;
		public Vec3d pos;
		public Quaternionf rot = new Quaternionf();
		/** 지름 (블록). 고리는 y 가 두께 배율 */
		public float width;
		public float height = 1.0F;
		public int age;
		public int life;
		int model;
		Step step;
		/** 마지막으로 보낸 모양 (같으면 다시 보내지 않는다) */
		float sentS = -1.0F;
		float sentH = -1.0F;
		final Quaternionf sentRot = new Quaternionf();

		public void kill() {
			life = Math.min(life, age);
		}

		boolean dead() {
			return prop == null || prop.isRemoved() || age > life;
		}
	}

	private static final List<Fx> ALL = new ArrayList<>();
	private static final Set<UUID> LIVE = new HashSet<>();

	private WaveFx() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WaveFx::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clear());
		// 서버가 갑자기 꺼져 남은 연출은 다시 불러올 때 지운다.
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity.getCommandTags().contains(TAG) && !LIVE.contains(entity.getUuid())) {
				entity.discard();
			}
		});
	}

	public static void clear() {
		for (Fx fx : ALL) {
			if (fx.prop != null) {
				fx.prop.discard();
			}
		}
		ALL.clear();
		LIVE.clear();
	}

	public static int count() {
		return ALL.size();
	}

	private static ItemStack stack(int model) {
		ItemStack stack = new ItemStack(SoundwaveMod.RESONANCE_WAVE);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of((float) model), List.of(), List.of(), List.of()));
		return stack;
	}

	public static Fx spawn(ServerWorld world, int model, Vec3d pos, int life, Step step) {
		if (ALL.size() >= MAX_LIVE) { // 너무 많으면 빈 연출 (부른 쪽은 그대로 위치를 바꾸거나 끝낼 수 있다)
			Fx empty = new Fx();
			empty.pos = pos;
			empty.life = life;
			return empty;
		}
		DisplayEntity.ItemDisplayEntity prop = new DisplayEntity.ItemDisplayEntity(EntityType.ITEM_DISPLAY, world);
		prop.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0.0F, 0.0F);
		// 밤이나 동굴에서도 눈부시게: 밝기를 최대로 고정 (예전에는 NBT 를 통째로 쓰고 읽어 무거웠다)
		((DisplayEntityAccessor) prop).soundwave$setBrightness(Brightness.FULL);
		((DisplayEntityAccessor) prop).soundwave$setViewRange(2.0F);
		prop.addCommandTag(TAG);
		((ItemDisplayEntityAccessor) prop).soundwave$setItemStack(stack(model));
		((ItemDisplayEntityAccessor) prop).soundwave$setTransformationMode(ModelTransformationMode.NONE);
		((DisplayEntityAccessor) prop).soundwave$setTeleportDuration(1);
		Fx fx = new Fx();
		fx.prop = prop;
		fx.pos = pos;
		fx.life = life;
		fx.step = step;
		fx.model = model;
		fx.width = 0.01F;
		pose(fx);
		LIVE.add(prop.getUuid());
		world.spawnEntity(prop);
		ALL.add(fx);
		return fx;
	}

	private static void pose(Fx fx) {
		float base = fx.model == RING ? RING_SIZE : ORB_SIZE;
		float s = Math.max(0.01F, fx.width / base);
		float h = fx.model == RING ? Math.max(0.01F, Math.min(s, 2.5F) * fx.height) : s;
		if (Math.abs(s - fx.sentS) < 1.0E-4F && Math.abs(h - fx.sentH) < 1.0E-4F && fx.rot.equals(fx.sentRot, 1.0E-5F)) {
			return; // 바뀐 게 없으면 보내지 않는다 (네트워크 절약)
		}
		fx.sentS = s;
		fx.sentH = h;
		fx.sentRot.set(fx.rot);
		DisplayEntityAccessor accessor = (DisplayEntityAccessor) fx.prop;
		accessor.soundwave$setTransformation(new AffineTransformation(new Vector3f(), new Quaternionf(fx.rot),
				new Vector3f(s, h, s), new Quaternionf()));
		accessor.soundwave$setInterpolationDuration(1);
		accessor.soundwave$setStartInterpolation(0);
	}

	private static void tick(MinecraftServer server) {
		for (Iterator<Fx> it = ALL.iterator(); it.hasNext(); ) {
			Fx fx = it.next();
			if (fx.dead()) {
				it.remove();
				if (fx.prop != null) {
					LIVE.remove(fx.prop.getUuid());
					fx.prop.discard();
				}
				continue;
			}
			fx.age++;
			if (fx.step != null) {
				fx.step.run(fx);
			}
			if (fx.prop.getX() != fx.pos.x || fx.prop.getY() != fx.pos.y || fx.prop.getZ() != fx.pos.z) {
				fx.prop.setPosition(fx.pos.x, fx.pos.y, fx.pos.z);
			}
			pose(fx);
		}
	}

	private static float easeOut(float t) {
		t = MathHelper.clamp(t, 0.0F, 1.0F);
		return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
	}

	/**
	 * 눈부신 하얀 음파 구슬이 부풀어 올랐다가 터진다. 터질 때 얇은 백색 충격파 고리가 퍼진다.
	 *
	 * @param radius 폭발 반경 (블록)
	 * @param grow   부푸는 시간 (틱)
	 */
	public static void burst(ServerWorld world, Vec3d center, double radius, int grow, boolean big) {
		float diameter = (float) radius * 2.0F;
		spawn(world, ORB, center, grow + 3, fx -> {
			if (fx.age <= grow) {
				fx.width = diameter * (0.12F + 0.88F * easeOut(fx.age / (float) grow));
			} else { // 마지막 3틱: 한 번 더 부풀었다가 사라진다.
				int k = fx.age - grow;
				fx.width = k == 1 ? diameter * 1.12F : k == 2 ? diameter * 0.7F : 0.01F;
			}
			fx.rot = new Quaternionf().rotationY(fx.age * 0.35F).rotateX(fx.age * 0.21F);
		});
		ring(world, center, diameter * 0.5F, diameter * 1.7F, grow + 7, new Quaternionf());
		if (big) { // 옥타브: 세로 고리 두 개가 더 퍼진다.
			ring(world, center, diameter * 0.4F, diameter * 1.4F, grow + 9,
					new Quaternionf().rotationX((float) (Math.PI / 2)));
			ring(world, center, diameter * 0.4F, diameter * 1.4F, grow + 9,
					new Quaternionf().rotationZ((float) (Math.PI / 2)));
		}
		sparkle(world, center, radius, big ? 2 : 1);
	}

	/** 얇게 퍼지며 사라지는 고리 */
	public static Fx ring(ServerWorld world, Vec3d center, float from, float to, int life, Quaternionf rot) {
		return spawn(world, RING, center, life, fx -> {
			float t = fx.age / (float) life;
			fx.width = from + (to - from) * easeOut(t);
			fx.height = 1.0F - t * 0.7F;
			fx.rot = rot;
			if (fx.age >= life) {
				fx.width = 0.01F;
			}
		});
	}

	/** 플레이어를 따라다니며 숨 쉬듯 커졌다 작아지는 주파수 고리 */
	public static Fx field(ServerWorld world, Supplier<Vec3d> follow, float diameter, int life) {
		return spawn(world, RING, follow.get(), life, fx -> {
			fx.pos = follow.get();
			float in = Math.min(1.0F, fx.age / 6.0F);
			float out = Math.min(1.0F, (life - fx.age) / 6.0F);
			fx.width = diameter * easeOut(in) * (0.94F + 0.06F * MathHelper.sin(fx.age * 0.8F)) * Math.max(0.0F, out);
			fx.height = 0.6F;
			fx.rot = new Quaternionf().rotationY(fx.age * 0.05F);
		});
	}

	/** 피치 하모닉스 탄: 작은 고밀도 구슬. 위치는 쏜 쪽에서 바꾼다. */
	public static Fx bolt(ServerWorld world, Vec3d pos, int life) {
		return spawn(world, ORB, pos, life, fx -> {
			fx.width = 0.55F + 0.08F * MathHelper.sin(fx.age * 1.7F);
			fx.rot = new Quaternionf().rotationY(fx.age * 0.6F).rotateZ(fx.age * 0.4F);
		});
	}

	/** 반경 가장자리에 흰 빛 알갱이와 반짝임 */
	static void sparkle(ServerWorld world, Vec3d c, double radius, int amount) {
		int points = (int) MathHelper.clamp(radius * 7 * amount, 10, 90);
		for (int i = 0; i < points; i++) {
			double a = world.random.nextDouble() * Math.PI * 2;
			double b = Math.acos(world.random.nextDouble() * 2 - 1);
			double x = Math.sin(b) * Math.cos(a) * radius;
			double y = Math.cos(b) * radius * 0.6;
			double z = Math.sin(b) * Math.sin(a) * radius;
			world.spawnParticles(i % 3 == 0 ? PALE : WHITE, c.x + x, c.y + y, c.z + z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		world.spawnParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 8 * amount, radius * 0.3, radius * 0.25,
				radius * 0.3, 0.12);
	}
}
