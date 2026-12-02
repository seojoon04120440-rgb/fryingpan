package kr.fryingpan;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** F: 화염 용오름. 앞쪽에 불기둥을 세워 적을 띄워 돌리며 태우고, 마지막에 터뜨려 날린다. */
public final class WokStorm {
	static final RegistryKey<DamageType> TORNADO =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("wok_tornado"));

	private static final class Storm {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d center;
		int age;
	}

	private static final Map<UUID, Storm> STORMS = new HashMap<>();

	private WokStorm() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WokStorm::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> STORMS.clear());
	}

	/** 지금 도는 용오름의 중심. 없으면 null */
	static Vec3d center(PlayerEntity player) {
		Storm storm = STORMS.get(player.getUuid());
		return storm == null || storm.owner != player ? null : storm.center;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !WokSkills.usable(player)
				|| STORMS.containsKey(player.getUuid())) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.WOK_BURNER);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.wok_storm_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		player.stopUsingItem();
		SkillCooldowns.start(player, FryingPanMod.WOK_BURNER, WokConfig.STORM_COOLDOWN
				- WokConfig.VALVE_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.PRESSURE_VALVE));
		Storm storm = new Storm();
		storm.owner = player;
		storm.world = world;
		storm.stack = stack;
		storm.center = place(world, player);
		STORMS.put(player.getUuid(), storm);
		WokSkills.light(world, stack, 24);
		WokSkills.send(player, WokAnim.STORM);
		player.sendMessage(Text.translatable("message.fryingpan.wok_storm").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_FIRECHARGE_USE, 1.6F, 0.6F);
		ShearSkills.play(world, storm.center, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 0.4F, 1.6F);
	}

	private static BlockHitResult ray(ServerWorld world, PlayerEntity player, Vec3d from, Vec3d to) {
		return world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, player));
	}

	/** 보는 방향(수평)으로 앞쪽의 바닥. 벽이 있으면 그 앞 */
	private static Vec3d place(ServerWorld world, PlayerEntity player) {
		Vec3d eye = player.getEyePos();
		Vec3d flat = Vec3d.fromPolar(0.0F, player.getYaw());
		BlockHitResult wall = ray(world, player, eye, eye.add(flat.multiply(WokConfig.STORM_DISTANCE)));
		Vec3d point = wall.getType() == HitResult.Type.MISS ? eye.add(flat.multiply(WokConfig.STORM_DISTANCE))
				: wall.getPos().add(flat.multiply(-0.8));
		BlockHitResult ground = ray(world, player, point, point.add(0.0, -12.0, 0.0));
		return ground.getType() == HitResult.Type.MISS ? new Vec3d(point.x, player.getY(), point.z) : ground.getPos();
	}

	private static void tick(MinecraftServer server) {
		STORMS.values().removeIf(storm -> {
			PlayerEntity owner = storm.owner;
			return owner.isRemoved() || !owner.isAlive() || owner.getWorld() != storm.world || !update(storm);
		});
	}

	private static boolean update(Storm storm) {
		int age = ++storm.age;
		ServerWorld world = storm.world;
		Vec3d center = storm.center;
		if (age >= WokConfig.STORM_TICKS) {
			blast(storm);
			return false;
		}
		if (age % 2 == 0) {
			whirl(world, center, age);
		}
		if (age % 8 == 1) {
			ShearSkills.play(world, center, SoundEvents.BLOCK_FIRE_AMBIENT, 2.0F, 0.6F);
			ShearSkills.play(world, center, SoundEvents.ENTITY_ENDER_DRAGON_FLAP, 0.7F, 0.6F);
		}
		int master = KitchenEnchants.level(storm.stack, KitchenEnchants.STORM_MASTER);
		for (LivingEntity target : caught(storm, WokConfig.STORM_RADIUS)) {
			if (!MeatHookSkills.boss(target)) {
				spin(target, center);
			}
			if (age % WokConfig.STORM_INTERVAL != 0 || !WokSkills.burn(world, storm.owner, storm.stack, target,
					TORNADO, WokConfig.STORM_DAMAGE + WokConfig.MASTER_TICK * master) || !target.isAlive()) {
				continue;
			}
			target.setOnFireFor(2);
			if (age % WokConfig.STORM_MARK_INTERVAL == 0) {
				WokHeat.add(world, storm.owner, storm.stack, target, 1);
			}
		}
		return true;
	}

	/** 반경 안에 있고 불기둥과의 사이가 막히지 않은 적 */
	private static java.util.List<LivingEntity> caught(Storm storm, double radius) {
		Vec3d center = storm.center;
		Box area = new Box(center, center).expand(radius + 1.0, 0.0, radius + 1.0)
				.stretch(0.0, WokConfig.STORM_HEIGHT, 0.0).stretch(0.0, -1.5, 0.0);
		return Targets.find(storm.world, storm.owner, area, false).stream().filter(target -> {
			Vec3d at = target.getBoundingBox().getCenter();
			return ShearSkills.mayHit(storm.owner, target)
					&& Math.hypot(at.x - center.x, at.z - center.z) <= radius + target.getWidth() / 2.0
					&& ray(storm.world, storm.owner, new Vec3d(center.x, Math.max(at.y, center.y + 0.5), center.z), at)
							.getType() == HitResult.Type.MISS;
		}).toList();
	}

	/** 중심으로 끌어당기면서 돌리고 띄운다. */
	private static void spin(LivingEntity target, Vec3d center) {
		double dx = target.getX() - center.x;
		double dz = target.getZ() - center.z;
		double distance = Math.max(0.05, Math.hypot(dx, dz));
		double inward = Math.max(-0.1, Math.min(0.35, (distance - 1.6) * 0.14));
		double swirl = Math.min(0.45, 0.15 + distance * 0.12);
		double lift = Math.max(-0.2, Math.min(0.42, (center.y + WokConfig.STORM_LIFT - target.getY()) * 0.18));
		target.setVelocity((-dz * swirl - dx * inward) / distance, lift, (dx * swirl - dz * inward) / distance);
		target.velocityModified = true;
		target.fallDistance = 0.0F;
	}

	private static void whirl(ServerWorld world, Vec3d center, int age) {
		for (int arm = 0; arm < 3; arm++) {
			for (int level = 0; level < 8; level++) {
				double height = level * WokConfig.STORM_HEIGHT / 8.0 + (age % 6) * 0.12;
				double radius = 0.7 + height * 0.42;
				double angle = age * 0.42 + height * 0.9 + arm * Math.PI * 2.0 / 3.0;
				world.spawnParticles(ParticleTypes.FLAME, center.x + Math.cos(angle) * radius, center.y + height,
						center.z + Math.sin(angle) * radius, 2, 0.12, 0.12, 0.12, 0.01);
			}
		}
		world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y + 1.4, center.z, 8, 0.2, 1.2, 0.2, 0.02);
		world.spawnParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y + WokConfig.STORM_HEIGHT, center.z, 3, 1.2,
				0.3, 1.2, 0.01);
		if (age % 6 == 0) {
			world.spawnParticles(ParticleTypes.LAVA, center.x, center.y + 0.2, center.z, 4, 1.2, 0.1, 1.2, 0.0);
		}
	}

	private static void blast(Storm storm) {
		ServerWorld world = storm.world;
		Vec3d center = storm.center;
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 1.5, center.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(ParticleTypes.FLAME, center.x, center.y + 1.5, center.z, 120, 0.8, 1.0, 0.8, 0.35);
		world.spawnParticles(ParticleTypes.LAVA, center.x, center.y + 0.5, center.z, 30, 2.0, 0.3, 2.0, 0.0);
		ShearSkills.play(world, center, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.6F, 0.8F);
		int master = KitchenEnchants.level(storm.stack, KitchenEnchants.STORM_MASTER);
		for (LivingEntity target : caught(storm, WokConfig.BLAST_RADIUS)) {
			if (!WokSkills.burn(world, storm.owner, storm.stack, target, TORNADO,
					WokConfig.BLAST_DAMAGE + WokConfig.MASTER_BLAST * master) || !target.isAlive()) {
				continue;
			}
			target.setOnFireFor(4);
			WokHeat.add(world, storm.owner, storm.stack, target, WokConfig.BLAST_MARKS);
			if (!MeatHookSkills.boss(target)) {
				double dx = target.getX() - center.x;
				double dz = target.getZ() - center.z;
				double distance = Math.hypot(dx, dz);
				if (distance < 0.05) {
					dx = 1.0;
					distance = 1.0;
				}
				target.setVelocity(dx / distance * WokConfig.BLAST_KNOCKBACK, 0.45,
						dz / distance * WokConfig.BLAST_KNOCKBACK);
				target.velocityModified = true;
			}
		}
		HitFeel.shake(storm.owner, 1.6F);
	}
}
