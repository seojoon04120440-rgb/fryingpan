package kr.fryingpan;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** 눈에 보이는 부분: 월드에 뜨는 거대 가위(두 날이 따로 움직임)와, 손에 든 가위가 벌어졌다 닫히는 모양 */
public final class ShearProps {
	// 아이템의 custom_model_data 값 (items/kitchen_shears.json)
	public static final int HALF_A = 1;      // 1인칭에서 날을 따로 그릴 때
	public static final int HALF_B = 2;
	public static final int OPEN = 3;        // 크게 벌린 모습
	public static final int SHUT = 4;        // 커진 채 닫힌 모습
	static final int PHANTOM_A = 5;          // 월드에 띄우는 날
	static final int PHANTOM_B = 6;

	static final class Pair {
		DisplayEntity.ItemDisplayEntity a;
		DisplayEntity.ItemDisplayEntity b;
		Quaternionf base;
		float size;
	}

	/** 잠깐 나타났다 사라지는 가위: angles 는 틱마다의 날 벌림 각도 */
	private static final class Flash {
		Pair pair;
		float[] angles;
		int age;
	}

	private static final class Frames {
		int start;
		int[] values;
	}

	private static final List<Flash> FLASHES = new ArrayList<>();
	private static final Map<ItemStack, Frames> FRAMES = new IdentityHashMap<>();

	private ShearProps() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ShearProps::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			FLASHES.forEach(flash -> remove(flash.pair));
			FLASHES.clear();
			FRAMES.keySet().forEach(stack -> stack.remove(DataComponentTypes.CUSTOM_MODEL_DATA));
			FRAMES.clear();
		});
	}

	public static ItemStack shape(int model) {
		ItemStack stack = new ItemStack(FryingPanMod.KITCHEN_SHEARS);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA, data(model));
		return stack;
	}

	private static CustomModelDataComponent data(int model) {
		return new CustomModelDataComponent(List.of((float) model), List.of(), List.of(), List.of());
	}

	/** 날이 향할 방향. roll 은 가위가 놓인 면을 앞을 축으로 기울이는 각도(도) */
	static Quaternionf facing(float yaw, float pitch, float roll) {
		return new Quaternionf().rotationY(-yaw * MathHelper.RADIANS_PER_DEGREE)
				.rotateX(pitch * MathHelper.RADIANS_PER_DEGREE)
				.rotateZ(roll * MathHelper.RADIANS_PER_DEGREE);
	}

	static Pair spawn(ServerWorld world, Vec3d pivot, Quaternionf base, float size, float open) {
		Pair pair = new Pair();
		pair.base = base;
		pair.size = size;
		pair.a = GiantPins.spawnProp(world, pivot, 0.0F, shape(PHANTOM_A), size);
		pair.b = GiantPins.spawnProp(world, pivot, 0.0F, shape(PHANTOM_B), size);
		pose(pair, open);
		return pair;
	}

	/** 두 날을 가운데에서 각각 open 도만큼 벌린다. */
	static void pose(Pair pair, float open) {
		float angle = open * MathHelper.RADIANS_PER_DEGREE;
		GiantPins.pose(pair.a, new Quaternionf(pair.base).rotateY(angle), pair.size);
		GiantPins.pose(pair.b, new Quaternionf(pair.base).rotateY(-angle), pair.size);
	}

	static void remove(Pair pair) {
		GiantPins.remove(pair.a);
		GiantPins.remove(pair.b);
	}

	static void flash(ServerWorld world, Vec3d pivot, Quaternionf base, float size, float... angles) {
		Flash flash = new Flash();
		flash.pair = spawn(world, pivot, base, size, angles[0]);
		flash.angles = angles;
		FLASHES.add(flash);
	}

	/** 플레이어 눈앞에 거대 가위를 잠깐 띄운다. */
	static void flash(ServerWorld world, PlayerEntity player, float roll, float size, float... angles) {
		Vec3d forward = Vec3d.fromPolar(player.getPitch() * 0.6F, player.getYaw());
		Vec3d pivot = player.getEyePos().add(0.0, -0.45, 0.0).add(forward.multiply(1.5));
		flash(world, pivot, facing(player.getYaw(), player.getPitch() * 0.6F, roll), size, angles);
	}

	/** 손에 든 가위의 모양을 틱마다 values 순서로 바꾸고, 끝나면 원래대로 돌린다. */
	static void frames(ServerWorld world, ItemStack stack, int... values) {
		Frames frames = new Frames();
		frames.start = world.getServer().getTicks();
		frames.values = values;
		FRAMES.put(stack, frames);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA, data(values[0]));
	}

	static boolean isFramed(ItemStack stack) {
		return FRAMES.containsKey(stack);
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		FRAMES.entrySet().removeIf(entry -> {
			ItemStack stack = entry.getKey();
			int index = now - entry.getValue().start;
			int[] values = entry.getValue().values;
			if (index >= values.length || index < 0) {
				stack.remove(DataComponentTypes.CUSTOM_MODEL_DATA);
				return true;
			}
			CustomModelDataComponent next = data(values[index]);
			if (!next.equals(stack.get(DataComponentTypes.CUSTOM_MODEL_DATA))) {
				stack.set(DataComponentTypes.CUSTOM_MODEL_DATA, next);
			}
			return false;
		});
		FLASHES.removeIf(flash -> {
			if (++flash.age >= flash.angles.length || flash.pair.a.isRemoved() || flash.pair.b.isRemoved()) {
				remove(flash.pair);
				return true;
			}
			pose(flash.pair, flash.angles[flash.age]);
			return false;
		});
	}
}
