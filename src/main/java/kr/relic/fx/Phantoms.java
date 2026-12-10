package kr.relic.fx;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import kr.relic.mixin.DisplayEntityAccessor;
import kr.relic.mixin.ItemDisplayEntityAccessor;
import kr.relic.registry.RelicItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;

/**
 * 반투명 3D 환영: 월드에 아이템 디스플레이 엔티티를 띄우고 매 틱 위치·회전·크기를 갱신한다 (클라이언트가 1틱씩 부드럽게 이어 줌).
 * 모양은 `relicblade:phantom` 아이템의 custom_model_data 문자열로 고르고, 색은 custom_model_data 색으로 물들인다
 * (assets/relicblade/items/phantom.json, 텍스처 textures/item/phantom/*.png — tools/gen_phantoms.py).
 * 항상 최대 밝기라 밤에도 빛나 보인다. 저장되지 않으며 서버가 꺼지면 사라진다.
 */
public final class Phantoms {
	public static final String TAG = "relicblade_phantom";
	/** 한 번에 떠 있을 수 있는 환영 수 (넘으면 가장 오래된 것부터 끈다) */
	public static final int LIMIT = 240;

	/** 환영 모양 (텍스처 이름) */
	public enum Kind {
		/** 부드러운 빛 덩어리 (보통 카메라를 향함) */
		GLOW("glow"),
		/** 초승달 참격 */
		CRESCENT("crescent"),
		/** 퍼지는 충격파 고리 */
		RING("ring"),
		/** 시계 눈금 고리 */
		CLOCK("clock"),
		/** 룬 원 */
		RUNE("rune"),
		/** 블랙홀 핵 (색을 입히지 않음) */
		VOID("void"),
		/** 붉은 달 (색을 입히지 않음) */
		MOON("moon"),
		/** 칼날 잔상 */
		BLADE("blade"),
		/** 네 갈래 별빛 */
		SPARK("spark"),
		/** 길게 늘어진 잔광 */
		STREAK("streak");

		public final String key;

		Kind(String key) {
			this.key = key;
		}
	}

	public interface Step {
		void run(Ghost ghost);
	}

	public static final class Ghost {
		DisplayEntity.ItemDisplayEntity prop;
		public Vec3d pos;
		public Quaternionf rot;
		/** 기본 크기 (블록) 와 축별 배율 */
		public float size;
		public float sx = 1.0F;
		public float sy = 1.0F;
		public float sz = 1.0F;
		/** life 동안 size 가 grow 배까지 커진다 (1 이면 그대로) */
		public float grow = 1.0F;
		public int age;
		public int life;
		/** 나타날 때·사라질 때 크기가 변하는 틱 수 */
		public int fade = 3;
		public Step step;

		/** 실제 디스플레이 엔티티 (테스트·디버그용) */
		public DisplayEntity.ItemDisplayEntity entity() {
			return prop;
		}

		public float progress() {
			return Math.min(1.0F, age / (float) Math.max(1, life));
		}

		public void kill() {
			life = Math.min(life, age + fade);
		}

		boolean dead() {
			return prop == null || prop.isRemoved() || age > life;
		}
	}

	private static final List<Ghost> ALL = new ArrayList<>();

	private Phantoms() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Phantoms::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clear());
		// 서버가 갑자기 꺼져 저장된 환영이 남아 있으면 불러올 때 지운다
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity.getCommandTags().contains(TAG) && ALL.stream().noneMatch(g -> g.prop == entity)) {
				entity.discard();
			}
		});
	}

	public static int count() {
		return ALL.size();
	}

	public static void clear() {
		for (Ghost ghost : ALL) {
			if (ghost.prop != null) {
				ghost.prop.discard();
			}
		}
		ALL.clear();
	}

	public static ItemStack stack(Kind kind, int color) {
		ItemStack stack = new ItemStack(RelicItems.PHANTOM);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of(), List.of(), List.of(kind.key), List.of(color & 0xFFFFFF)));
		return stack;
	}

	/**
	 * 환영 하나. billboard 면 항상 카메라를 향한다 (빛 덩어리·별빛·블랙홀 핵).
	 * rot 은 모양의 평면(기본: 남북으로 선 정사각형)을 어떻게 돌릴지.
	 */
	public static Ghost spawn(ServerWorld world, Kind kind, int color, Vec3d pos, Quaternionf rot, float size, int life,
			boolean billboard) {
		while (ALL.size() >= LIMIT) {
			Ghost old = ALL.remove(0);
			if (old.prop != null) {
				old.prop.discard();
			}
		}
		Ghost ghost = new Ghost();
		ghost.pos = pos;
		ghost.rot = rot;
		ghost.size = size;
		ghost.life = life;
		DisplayEntity.ItemDisplayEntity prop = new DisplayEntity.ItemDisplayEntity(EntityType.ITEM_DISPLAY, world);
		prop.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0.0F, 0.0F);
		prop.addCommandTag(TAG);
		((ItemDisplayEntityAccessor) prop).relicblade$setItemStack(stack(kind, color));
		((ItemDisplayEntityAccessor) prop).relicblade$setTransformationMode(ModelTransformationMode.NONE);
		DisplayEntityAccessor accessor = (DisplayEntityAccessor) prop;
		accessor.relicblade$setTeleportDuration(1);
		accessor.relicblade$setBrightness(Brightness.FULL);
		accessor.relicblade$setViewRange(2.0F);
		if (billboard) {
			accessor.relicblade$setBillboardMode(DisplayEntity.BillboardMode.CENTER);
		}
		pose(prop, rot, new Vector3f(0.01F, 0.01F, 0.01F), 0);
		ghost.prop = prop;
		// 목록에 먼저 넣는다: 스폰 순간 ENTITY_LOAD 정리가 '모르는 환영'으로 보고 지우지 않게
		ALL.add(ghost);
		world.spawnEntity(prop);
		return ghost;
	}

	private static void pose(DisplayEntity.ItemDisplayEntity prop, Quaternionf rot, Vector3f scale, int interpolate) {
		DisplayEntityAccessor accessor = (DisplayEntityAccessor) prop;
		accessor.relicblade$setTransformation(new AffineTransformation(new Vector3f(), new Quaternionf(rot), scale, new Quaternionf()));
		accessor.relicblade$setInterpolationDuration(interpolate);
		accessor.relicblade$setStartInterpolation(0);
	}

	private static float envelope(Ghost ghost) {
		float in = Math.min(1.0F, (ghost.age + 1) / (float) Math.max(1, ghost.fade));
		float out = Math.min(1.0F, Math.max(0.0F, (ghost.life - ghost.age + 1) / (float) Math.max(1, ghost.fade)));
		return Math.min(in, out);
	}

	private static void tick(MinecraftServer server) {
		if (ALL.isEmpty()) {
			return;
		}
		for (Ghost ghost : List.copyOf(ALL)) {
			if (ghost.dead()) {
				ALL.remove(ghost);
				if (ghost.prop != null) {
					ghost.prop.discard();
				}
				continue;
			}
			ghost.age++;
			if (ghost.step != null) {
				ghost.step.run(ghost);
			}
			float g = 1.0F + (ghost.grow - 1.0F) * (1.0F - (float) Math.pow(1.0F - ghost.progress(), 2));
			float s = Math.max(0.01F, ghost.size * g * envelope(ghost));
			ghost.prop.setPosition(ghost.pos.x, ghost.pos.y, ghost.pos.z);
			pose(ghost.prop, ghost.rot, new Vector3f(s * ghost.sx, s * ghost.sy, s * ghost.sz), 1);
		}
	}
}
