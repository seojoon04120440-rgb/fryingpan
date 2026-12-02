package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** F: 파마산 블리자드. 거대한 강판을 세워 갈아 내며 앞쪽 부채꼴에 치즈 눈보라를 일으킨다. */
public final class GraterBlizzard {
	static final RegistryKey<DamageType> BLIZZARD =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("cheese_blizzard"));

	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		int age;
		DisplayEntity.ItemDisplayEntity giant;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();
	private static final Map<UUID, Integer> READY = new HashMap<>();

	private GraterBlizzard() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(GraterBlizzard::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CASTS.values().forEach(cast -> GiantPins.remove(cast.giant));
			CASTS.clear();
			READY.clear();
		});
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !GraterSkills.usable(player)
				|| CASTS.containsKey(player.getUuid())) {
			return;
		}
		int now = world.getServer().getTicks();
		int ready = READY.getOrDefault(player.getUuid(), 0);
		// 서버를 다시 열면 틱이 0 부터라서, 터무니없이 먼 시각은 무시한다.
		if (now < ready && ready - now <= GraterConfig.BLIZZARD_COOLDOWN) {
			player.sendMessage(Text.translatable("message.fryingpan.blizzard_wait", (ready - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		int cooldown = GraterConfig.BLIZZARD_COOLDOWN
				- GraterConfig.AGED_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.AGED_CHEESE);
		READY.put(player.getUuid(), now + cooldown);
		SkillCooldowns.start(player, FryingPanMod.CHEESE_GRATER, cooldown);
		player.stopUsingItem();

		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.giant = GiantPins.spawnProp(world, anchor(player), 0.0F,
				new ItemStack(FryingPanMod.CHEESE_GRATER), 0.4F);
		CASTS.put(player.getUuid(), cast);
		GraterSkills.send(player, GraterAnim.BLIZZARD);
		player.sendMessage(Text.translatable("message.fryingpan.blizzard").formatted(Formatting.YELLOW,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_ANVIL_PLACE, 0.8F, 0.7F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RETURN, 1.2F, 0.5F);
	}

	private static Vec3d anchor(PlayerEntity player) {
		return player.getPos().add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(2.4)).add(0.0, 0.9, 0.0);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 기절하면 눈보라가 그친다.
			if (owner.isRemoved() || owner.getWorld() != cast.world || !GraterSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				GiantPins.remove(cast.giant);
				CASTS.remove(owner.getUuid(), cast);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		PlayerEntity owner = cast.owner;
		ServerWorld world = cast.world;
		Vec3d anchor = anchor(owner);
		boolean storm = age > GraterConfig.BLIZZARD_WINDUP;
		// 커지며 세워지고, 갈아 내는 동안에는 위아래로 빠르게 떤다.
		float grow = Math.min(1.0F, age / (float) GraterConfig.BLIZZARD_WINDUP);
		float size = 0.4F + (GraterConfig.BLIZZARD_PROP_SIZE - 0.4F) * grow;
		double shake = storm ? (age % 2 == 0 ? 0.14 : -0.14) : 0.0;
		cast.giant.setPosition(anchor.x, anchor.y + shake, anchor.z);
		GiantPins.pose(cast.giant, new Quaternionf()
				.rotationY(-owner.getYaw() * MathHelper.RADIANS_PER_DEGREE)
				.rotateZ(storm ? (age % 2 == 0 ? 0.05F : -0.05F) : 0.0F), size);
		owner.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 5, 1, false, false, false));
		if (storm) {
			blow(cast, anchor);
		}
		return age < GraterConfig.BLIZZARD_WINDUP + GraterConfig.BLIZZARD_TICKS;
	}

	private static double range(Cast cast) {
		return GraterConfig.BLIZZARD_RANGE
				+ GraterConfig.AGED_RANGE * KitchenEnchants.level(cast.stack, KitchenEnchants.AGED_CHEESE);
	}

	/** 시전자 앞 부채꼴 안에서 보이는 대상 */
	private static List<LivingEntity> zone(Cast cast) {
		PlayerEntity owner = cast.owner;
		double range = range(cast);
		Vec3d forward = Vec3d.fromPolar(0.0F, owner.getYaw());
		double cos = Math.cos(Math.toRadians(GraterConfig.BLIZZARD_ANGLE));
		return Targets.find(cast.world, owner, owner.getBoundingBox().expand(range + 1.0, 4.0, range + 1.0), true)
				.stream().filter(target -> {
					Vec3d to = new Vec3d(target.getX() - owner.getX(), 0.0, target.getZ() - owner.getZ());
					double flat = to.length();
					return GraterSkills.mayHit(owner, target) && flat <= range + target.getWidth() / 2.0
							&& (flat < 1.0 || to.normalize().dotProduct(forward) >= cos);
				}).toList();
	}

	private static void blow(Cast cast, Vec3d anchor) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		int time = cast.age - GraterConfig.BLIZZARD_WINDUP;
		double range = range(cast);
		// 눈보라: 강판에서 뿜어 나와 부채꼴로 퍼지는 가루
		for (int i = 0; i < 12; i++) { // 입자 하나가 패킷 하나라 수를 아낀다.
			float yaw = owner.getYaw() + (float) ((world.random.nextDouble() - 0.5) * 2.0 * GraterConfig.BLIZZARD_ANGLE);
			Vec3d dir = Vec3d.fromPolar((float) ((world.random.nextDouble() - 0.5) * 16.0), yaw);
			double reach = world.random.nextDouble() * (range - 1.5);
			Vec3d at = anchor.add(dir.multiply(reach)).add(0.0, (world.random.nextDouble() - 0.5) * 1.6, 0.0);
			ParticleEffect particle = i % 3 == 0 ? GraterSkills.CHEESE
					: i % 3 == 1 ? GraterSkills.POWDER : ParticleTypes.SNOWFLAKE;
			// 개수 0 은 뒤의 값을 날아가는 방향으로 쓴다.
			world.spawnParticles(particle, at.x, at.y, at.z, 0, dir.x, dir.y, dir.z, 0.55);
		}
		if (time % 3 == 0) {
			Vec3d at = anchor.add(Vec3d.fromPolar(0.0F, owner.getYaw()).multiply(1.0 + world.random.nextDouble() * 4.0));
			world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y - 0.3, at.z, 6, 0.8, 0.5, 0.8, 0.12);
			ShearSkills.play(world, anchor, SoundEvents.BLOCK_GRINDSTONE_USE, 0.9F, 1.3F + (time % 6) * 0.1F);
		}
		if (time % 20 == 1) {
			ShearSkills.play(world, anchor, SoundEvents.ITEM_ELYTRA_FLYING, 0.8F, 1.6F);
		}
		float damage = GraterConfig.BLIZZARD_DAMAGE
				+ GraterConfig.FINE_BLIZZARD * KitchenEnchants.level(cast.stack, KitchenEnchants.FINE_BLADES);
		for (LivingEntity target : zone(cast)) {
			if (target.canFreeze()) {
				target.setFrozenTicks(Math.min(target.getMinFreezeDamageTicks() + 40,
						target.getFrozenTicks() + GraterConfig.BLIZZARD_FREEZE));
			}
			if (time % GraterConfig.BLIZZARD_HIT_INTERVAL != 1) {
				continue;
			}
			Strikes.weapon = cast.stack;
			boolean hit = ShearSkills.pierce(world, owner, target, BLIZZARD, damage);
			Strikes.weapon = null;
			if (!hit || !target.isAlive()) {
				continue;
			}
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, GraterConfig.BLIZZARD_BLIND, 0));
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, GraterConfig.BLIZZARD_SLOW,
					GraterConfig.BLIZZARD_SLOW_LEVEL));
			if (time % GraterConfig.BLIZZARD_BLEED_INTERVAL == 1) {
				CleaverBleed.add(world, owner, new CleaverBleed.ItemStackLevel(0), target, 1);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 2, 0.25, 0.35, 0.25, 0.0);
		}
	}
}
