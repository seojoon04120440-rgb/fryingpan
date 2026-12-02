package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** F: 콜드 스냅. 문을 활짝 열어 사방에 한파를 터뜨린다. 블록은 바꾸지 않는다. */
public final class ColdSnap {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		int age;
		Vec3d center; // 터지기 전에는 null
		final List<DisplayEntity.ItemDisplayEntity> spikes = new ArrayList<>();
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private ColdSnap() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ColdSnap::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CASTS.values().forEach(ColdSnap::finish);
			CASTS.clear();
		});
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static boolean isOpen(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player && cast.age >= FridgeConfig.SNAP_OPEN_TICK
				&& player.getMainHandStack() == cast.stack;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !FridgeSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player)) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.REFRIGERATOR);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.fridge_snap_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.REFRIGERATOR, FridgeConfig.SNAP_COOLDOWN
				- FridgeConfig.SAVER_SNAP * KitchenEnchants.level(stack, KitchenEnchants.ENERGY_SAVER));
		FridgeSkills.cancel(player);
		player.stopUsingItem();
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		CASTS.put(player.getUuid(), cast);
		FridgeSkills.refresh(player);
		FridgeSkills.send(player, FridgeAnim.SNAP);
		player.sendMessage(Text.translatable("message.fryingpan.fridge_snap").formatted(Formatting.AQUA,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_BREEZE_CHARGE, 1.5F, 0.6F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.0F, 1.8F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 터지기 전에 바꿔 들거나 죽거나 기절하면 멈춘다.
			boolean held = !owner.isRemoved() && owner.getWorld() == cast.world && FridgeSkills.usable(owner)
					&& owner.getMainHandStack() == cast.stack;
			if ((cast.center == null && !held) || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				finish(cast);
				FridgeSkills.refresh(owner);
			}
		}
	}

	private static void finish(Cast cast) {
		cast.spikes.forEach(GiantPins::remove);
		cast.spikes.clear();
		FridgeItem.setLook(cast.stack, FridgeItem.CLOSED);
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		if (age == FridgeConfig.SNAP_OPEN_TICK) {
			FridgeSkills.refresh(owner);
			ShearSkills.play(world, owner.getPos(), SoundEvents.BLOCK_IRON_DOOR_OPEN, 1.6F, 0.5F);
		}
		if (age < FridgeConfig.SNAP_TICK) { // 냉기가 몸 쪽으로 모인다.
			double ring = 3.0 * (1.0 - (double) age / FridgeConfig.SNAP_TICK) + 0.5;
			for (int i = 0; i < 12; i++) {
				double angle = i * Math.PI / 6.0 + age * 0.35;
				world.spawnParticles(ParticleTypes.SNOWFLAKE, owner.getX() + Math.cos(angle) * ring,
						owner.getY() + 0.4 + (i % 3) * 0.5, owner.getZ() + Math.sin(angle) * ring, 1, 0.05, 0.05, 0.05,
						0.0);
			}
		} else if (age == FridgeConfig.SNAP_TICK) {
			burst(cast);
		} else {
			blizzard(cast, age - FridgeConfig.SNAP_TICK);
		}
		return age < FridgeConfig.SNAP_END;
	}

	private static void burst(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		int deep = KitchenEnchants.level(stack, KitchenEnchants.DEEP_FREEZE);
		cast.center = owner.getPos();
		owner.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, FridgeConfig.SNAP_GUARD_TICKS, 1));
		for (LivingEntity target : around(cast)) {
			float bonus = FridgeChill.bonus(deep, target);
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, owner, stack, target, FridgeConfig.SNAP_DAMAGE)) {
				continue;
			}
			if (target.isAlive()) {
				FridgeSkills.frost(world, owner, stack, target, FridgeConfig.SNAP_COLD + bonus);
			}
			if (target.isAlive()) {
				Vec3d away = target.getPos().subtract(cast.center);
				Strikes.knockback(world, owner, stack, target, FridgeConfig.SNAP_KNOCKBACK, away.x, away.z);
				if (!MeatHookSkills.boss(target)) {
					Vec3d velocity = target.getVelocity();
					target.setVelocity(velocity.x, Math.max(velocity.y, FridgeConfig.SNAP_LIFT), velocity.z);
					target.velocityModified = true;
				}
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,
						FridgeConfig.SNAP_SLOW_TICKS, 3), owner);
				FridgeChill.freeze(world, target,
						FridgeConfig.SNAP_FREEZE + FridgeConfig.DEEP_FREEZE_TICKS * deep,
						FridgeConfig.SNAP_FREEZE_DELAY);
			}
		}
		for (int i = 0; i < FridgeConfig.SNAP_SPIKES; i++) {
			double angle = i * Math.PI * 2.0 / FridgeConfig.SNAP_SPIKES;
			Vec3d at = cast.center.add(Math.cos(angle) * 4.5, 0.3, Math.sin(angle) * 4.5);
			if (GiantPins.isSolid(world, at.x, at.y, at.z)) {
				continue;
			}
			DisplayEntity.ItemDisplayEntity spike = GiantPins.spawnProp(world, at, 0.0F,
					new ItemStack(Items.PACKED_ICE), 0.2F);
			cast.spikes.add(spike);
		}
		Vec3d at = cast.center.add(0.0, 1.0, 0.0);
		world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 6, 1.5, 0.5, 1.5, 0.0);
		world.spawnParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 220, 0.8, 0.6, 0.8, 0.45);
		world.spawnParticles(FridgeChill.ICE, at.x, at.y, at.z, 90, 2.0, 0.8, 2.0, 0.3);
		world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 50, 0.6, 0.3, 0.6, 0.3);
		ShearSkills.play(world, at, SoundEvents.ENTITY_BREEZE_WIND_BURST, 2.0F, 0.5F);
		ShearSkills.play(world, at, SoundEvents.BLOCK_GLASS_BREAK, 2.0F, 0.5F);
		ShearSkills.play(world, at, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.9F, 1.4F);
		HitFeel.shake(owner, 1.8F);
	}

	private static List<LivingEntity> around(Cast cast) {
		double radius = FridgeConfig.SNAP_RADIUS;
		Box box = new Box(cast.center, cast.center).expand(radius + 2.0, 4.0, radius + 2.0);
		return Targets.find(cast.world, cast.owner, box, true).stream()
				.filter(target -> Math.hypot(target.getX() - cast.center.x, target.getZ() - cast.center.z)
						<= radius + target.getWidth() / 2.0 && ShearSkills.mayHit(cast.owner, target))
				.toList();
	}

	/** 바깥으로 번지는 서리 고리, 솟는 얼음 기둥, 잠시 이어지는 눈보라 */
	private static void blizzard(Cast cast, int step) {
		ServerWorld world = cast.world;
		Vec3d center = cast.center;
		if (step <= 8) {
			double reach = FridgeConfig.SNAP_RADIUS * step / 8.0;
			for (int i = 0; i < 36; i++) {
				double angle = i * Math.PI / 18.0;
				double x = center.x + Math.cos(angle) * reach;
				double z = center.z + Math.sin(angle) * reach;
				world.spawnParticles(ParticleTypes.SNOWFLAKE, x, center.y + 0.3, z, 3, 0.15, 0.2, 0.15, 0.02);
				if (i % 3 == 0) {
					world.spawnParticles(FridgeChill.ICE, x, center.y + 0.2, z, 3, 0.2, 0.1, 0.2, 0.05);
				}
			}
		}
		float height = 1.8F * Math.min(1.0F, step / 5.0F);
		for (DisplayEntity.ItemDisplayEntity spike : cast.spikes) {
			// 모델의 z 축을 세워서 위로 길게 늘인다.
			GiantPins.stretch(spike, new Quaternionf().rotationX((float) -Math.PI / 2.0F), 0.35F, height);
		}
		for (int i = 0; i < 24; i++) {
			double angle = world.random.nextDouble() * Math.PI * 2.0;
			double distance = world.random.nextDouble() * FridgeConfig.SNAP_RADIUS;
			world.spawnParticles(ParticleTypes.SNOWFLAKE, center.x + Math.cos(angle) * distance,
					center.y + 0.3 + world.random.nextDouble() * 3.0, center.z + Math.sin(angle) * distance, 0,
					-Math.sin(angle), -0.15, Math.cos(angle), 0.35);
		}
		if (step % 6 == 0) {
			int deep = KitchenEnchants.level(cast.stack, KitchenEnchants.DEEP_FREEZE);
			around(cast).forEach(target -> FridgeChill.add(world, target, 1, deep));
			ShearSkills.play(world, center, SoundEvents.BLOCK_POWDER_SNOW_STEP, 2.0F, 0.5F);
		}
	}
}
