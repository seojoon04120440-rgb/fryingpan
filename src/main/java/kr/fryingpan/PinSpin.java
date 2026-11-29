package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 우클릭 "빙글빙글 휘두르기": 대왕 밀대가 몸 주위를 한 바퀴 돌며 사방의 적을 쳐낸다. */
final class PinSpin {
	private static final float LENGTH = 1.46F;  // 길이 약 3.2블록
	private static final float GIRTH = 1.2F;
	private static final double INNER = 0.6;    // 몸에서 밀대 안쪽 끝까지
	private static final double HEIGHT = 0.9;

	private static final class Spin {
		PlayerEntity owner;
		ServerWorld world;
		DisplayEntity.ItemDisplayEntity pin;
		ItemStack weapon;
		float scale;
		double startAngle; // 도. (cos, sin) = (x, z) 방향
		int age;
		final Set<UUID> hit = new HashSet<>();
	}

	private static final List<Spin> SPINS = new ArrayList<>();

	private PinSpin() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> SPINS.removeIf(spin -> !step(spin)));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SPINS.clear());
	}

	static void start(ServerWorld world, PlayerEntity player) {
		Spin spin = new Spin();
		spin.owner = player;
		spin.world = world;
		spin.weapon = player.getMainHandStack().copy();
		spin.scale = 1.0F + PinConfig.GIANT_SCALE * KitchenEnchants.level(spin.weapon, KitchenEnchants.GIANT);
		spin.startAngle = player.getYaw() + 180.0; // 오른쪽에서 시작해 앞을 지나 왼쪽으로
		spin.pin = GiantPins.spawn(world, center(spin, spin.startAngle), (float) spin.startAngle,
				LENGTH * spin.scale, GIRTH);
		SPINS.add(spin);
		player.getItemCooldownManager().set(player.getMainHandStack(), PinConfig.SPIN_COOLDOWN);

		// 본인과 주변 플레이어 화면에서 휘두르는 모션을 재생한다.
		if (player instanceof ServerPlayerEntity serverPlayer) {
			SpinPayload payload = new SpinPayload(player.getId());
			ServerPlayNetworking.send(serverPlayer, payload);
			for (ServerPlayerEntity viewer : PlayerLookup.tracking(serverPlayer)) {
				if (viewer != serverPlayer) {
					ServerPlayNetworking.send(viewer, payload);
				}
			}
		}
		world.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1.0F, 0.6F);
	}

	private static Vec3d center(Spin spin, double angle) {
		double radians = Math.toRadians(angle);
		double distance = INNER + (PinConfig.SPIN_RADIUS - INNER) / 2.0 * spin.scale;
		return spin.owner.getPos().add(Math.cos(radians) * distance, HEIGHT, Math.sin(radians) * distance);
	}

	private static boolean step(Spin spin) {
		if (spin.age++ >= PinConfig.SPIN_TICKS || spin.owner.isRemoved() || !spin.owner.isAlive()
				|| spin.owner.getWorld() != spin.world || spin.pin.isRemoved()) {
			GiantPins.remove(spin.pin);
			return false;
		}
		double swept = 360.0 * spin.age / PinConfig.SPIN_TICKS;
		double angle = spin.startAngle - swept;
		Vec3d at = center(spin, angle);
		spin.pin.refreshPositionAndAngles(at.x, at.y, at.z, MathHelper.wrapDegrees((float) angle), 0.0F);
		GiantPins.roll(spin.pin, spin.age * 0.8F, LENGTH * spin.scale, GIRTH);
		spin.world.spawnParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		if (spin.age == PinConfig.SPIN_TICKS / 2) {
			spin.world.playSound(null, at.x, at.y, at.z,
					SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1.0F, 0.5F);
		}
		hit(spin, swept);
		return true;
	}

	/** 지금까지 밀대가 지나간 각도 안에 있는 대상을 한 번씩 때린다. */
	private static void hit(Spin spin, double swept) {
		double radius = INNER + (PinConfig.SPIN_RADIUS - INNER) * spin.scale;
		Vec3d origin = spin.owner.getPos();
		Box area = spin.owner.getBoundingBox().expand(radius + 1.0, 1.0, radius + 1.0);
		for (LivingEntity target : Targets.find(spin.world, spin.owner, area, true)) {
			double dx = target.getX() - origin.x;
			double dz = target.getZ() - origin.z;
			double reach = radius + target.getWidth() / 2.0;
			double bearing = Math.toDegrees(Math.atan2(dz, dx));
			double passedAt = ((spin.startAngle - bearing) % 360.0 + 360.0) % 360.0;
			if (dx * dx + dz * dz > reach * reach || passedAt > swept || !spin.hit.add(target.getUuid())) {
				continue;
			}
			if (Strikes.hit(spin.world, spin.owner, spin.weapon, target, PinConfig.SPIN_DAMAGE)) {
				Strikes.knockback(spin.world, spin.owner, spin.weapon, target, PinConfig.SPIN_KNOCKBACK, dx, dz);
				int sticky = KitchenEnchants.level(spin.weapon, KitchenEnchants.STICKY);
				if (sticky > 0) {
					target.addStatusEffect(new StatusEffectInstance(
							StatusEffects.SLOWNESS, PinConfig.STICKY_SLOW_TICKS, sticky));
				}
			}
		}
	}
}
