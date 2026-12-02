package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import kr.fryingpan.mixin.DisplayEntityAccessor;
import kr.fryingpan.mixin.ItemDisplayEntityAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 월드에 보이는 대왕 밀대와 가스통(아이템 디스플레이 엔티티)을 만들고 정리한다. */
final class GiantPins {
	static final String TAG = "fryingpan_giant_pin";

	private static final Map<UUID, Entity> LIVE = new HashMap<>();
	private static final List<Entity> STALE = new ArrayList<>();

	private GiantPins() {
	}

	static void register() {
		// 비정상 종료 등으로 월드에 남은 밀대는 불러올 때 지운다.
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity.getCommandTags().contains(TAG) && !LIVE.containsKey(entity.getUuid())) {
				STALE.add(entity);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			STALE.forEach(Entity::discard);
			STALE.clear();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			List.copyOf(LIVE.values()).forEach(GiantPins::remove);
			STALE.clear();
		});
	}

	static DisplayEntity.ItemDisplayEntity spawn(ServerWorld world, Vec3d pos, float yaw, float length, float girth) {
		return spawn(world, pos, yaw, new ItemStack(FryingPanMod.ROLLING_PIN), length, girth);
	}

	/** 던진 가스통처럼 아이템 모양을 월드에 띄운다. */
	static DisplayEntity.ItemDisplayEntity spawnProp(ServerWorld world, Vec3d pos, float yaw, ItemStack stack, float size) {
		return spawn(world, pos, yaw, stack, size, size);
	}

	private static DisplayEntity.ItemDisplayEntity spawn(ServerWorld world, Vec3d pos, float yaw, ItemStack stack,
			float length, float girth) {
		DisplayEntity.ItemDisplayEntity pin = new DisplayEntity.ItemDisplayEntity(EntityType.ITEM_DISPLAY, world);
		pin.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0.0F);
		pin.addCommandTag(TAG);
		((ItemDisplayEntityAccessor) pin).fryingpan$setItemStack(stack);
		((ItemDisplayEntityAccessor) pin).fryingpan$setTransformationMode(ModelTransformationMode.NONE);
		((DisplayEntityAccessor) pin).fryingpan$setTeleportDuration(1);
		roll(pin, 0.0F, length, girth);
		LIVE.put(pin.getUuid(), pin);
		world.spawnEntity(pin);
		return pin;
	}

	/** 긴 축(X)을 중심으로 angle 라디안만큼 돌린 모습으로 부드럽게 바꾼다. */
	static void roll(DisplayEntity.ItemDisplayEntity pin, float angle, float length, float girth) {
		DisplayEntityAccessor accessor = (DisplayEntityAccessor) pin;
		accessor.fryingpan$setTransformation(new AffineTransformation(new Vector3f(),
				new Quaternionf().rotationX(angle), new Vector3f(length, girth, girth), new Quaternionf()));
		accessor.fryingpan$setInterpolationDuration(1);
		accessor.fryingpan$setStartInterpolation(0);
	}

	/** 아이템 모양을 원하는 방향으로 돌린다. */
	static void pose(DisplayEntity.ItemDisplayEntity prop, Quaternionf rotation, float size) {
		DisplayEntityAccessor accessor = (DisplayEntityAccessor) prop;
		accessor.fryingpan$setTransformation(new AffineTransformation(new Vector3f(), new Quaternionf(rotation),
				new Vector3f(size, size, size), new Quaternionf()));
		accessor.fryingpan$setInterpolationDuration(1);
		accessor.fryingpan$setStartInterpolation(0);
	}

	/** 길쭉하게 늘인다. 모델의 z 가 length 칸, 굵기는 girth 배. */
	static void stretch(DisplayEntity.ItemDisplayEntity prop, Quaternionf rotation, float girth, float length) {
		DisplayEntityAccessor accessor = (DisplayEntityAccessor) prop;
		accessor.fryingpan$setTransformation(new AffineTransformation(new Vector3f(), new Quaternionf(rotation),
				new Vector3f(girth, girth, length), new Quaternionf()));
		accessor.fryingpan$setInterpolationDuration(1);
		accessor.fryingpan$setStartInterpolation(0);
	}

	static void remove(Entity pin) {
		LIVE.remove(pin.getUuid());
		pin.discard();
	}

	static boolean isSolid(ServerWorld world, double x, double y, double z) {
		BlockPos pos = BlockPos.ofFloored(x, y, z);
		return !world.getBlockState(pos).getCollisionShape(world, pos).isEmpty();
	}
}
