package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** F: 거대 가위 일섬. 5칸짜리 가위가 180도로 벌어져 앞의 적을 모은 뒤 한 번에 자른다. */
public final class ShearFinale {
	static final RegistryKey<DamageType> GUILLOTINE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("guillotine"));

	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack shears;
		Vec3d origin;
		Vec3d forward;
		float yaw;
		int age;
		ShearProps.Pair giant;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();
	private static final Map<UUID, Integer> READY = new HashMap<>();

	private ShearFinale() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ShearFinale::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CASTS.values().forEach(cast -> ShearProps.remove(cast.giant));
			CASTS.clear();
			READY.clear();
		});
	}

	static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !ShearSkills.usable(player)
				|| CASTS.containsKey(player.getUuid())) {
			return;
		}
		int now = world.getServer().getTicks();
		int ready = READY.getOrDefault(player.getUuid(), 0);
		// 서버를 다시 열면 틱이 0 부터라서, 터무니없이 먼 시각은 무시한다.
		if (now < ready && ready - now <= ShearsConfig.FINALE_COOLDOWN) {
			player.sendMessage(Text.translatable("message.fryingpan.finale_wait", (ready - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack shears = player.getMainHandStack();
		int cooldown = ShearsConfig.FINALE_COOLDOWN
				- ShearsConfig.GRAND_COOLDOWN * KitchenEnchants.level(shears, KitchenEnchants.GRAND_CUT);
		READY.put(player.getUuid(), now + cooldown);
		SkillCooldowns.start(player, FryingPanMod.KITCHEN_SHEARS, cooldown, true);
		player.stopUsingItem();

		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.shears = shears;
		cast.origin = player.getPos();
		cast.yaw = player.getYaw();
		cast.forward = Vec3d.fromPolar(0.0F, cast.yaw);
		cast.giant = ShearProps.spawn(world, cast.origin.add(cast.forward.multiply(1.4)).add(0.0, 1.0, 0.0),
				ShearProps.facing(cast.yaw, 0.0F, 0.0F), ShearsConfig.FINALE_PROP_SIZE, 0.0F);
		CASTS.put(player.getUuid(), cast);
		int[] frames = new int[ShearsConfig.FINALE_STRIKE + 6];
		for (int i = 0; i < frames.length; i++) {
			frames[i] = i < ShearsConfig.FINALE_STRIKE ? ShearProps.OPEN : ShearProps.SHUT;
		}
		ShearProps.frames(world, shears, frames);
		ShearSkills.send(player, ShearAnim.FINALE);
		player.sendMessage(Text.translatable("message.fryingpan.finale").formatted(Formatting.AQUA), true);
		ShearSkills.play(world, cast.origin, SoundEvents.ITEM_TRIDENT_RETURN, 1.4F, 0.6F);
		ShearSkills.play(world, cast.origin, SoundEvents.BLOCK_ANVIL_PLACE, 0.8F, 0.6F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != cast.world || !update(cast)) {
				ShearProps.remove(cast.giant);
				CASTS.remove(owner.getUuid(), cast);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		if (age <= 8) { // 180도로 벌리기
			float t = age / 8.0F;
			ShearProps.pose(cast.giant, 90.0F * t * (2.0F - t));
		} else if (age > ShearsConfig.FINALE_CLOSE && age <= ShearsConfig.FINALE_STRIKE) { // 단숨에 닫기
			float t = (age - ShearsConfig.FINALE_CLOSE)
					/ (float) (ShearsConfig.FINALE_STRIKE - ShearsConfig.FINALE_CLOSE);
			ShearProps.pose(cast.giant, 90.0F - 96.0F * t * t);
		}
		if (age >= ShearsConfig.FINALE_PULL_START && age < ShearsConfig.FINALE_STRIKE) {
			gather(cast);
		}
		if (age == ShearsConfig.FINALE_STRIKE) {
			strike(cast);
		}
		return age < ShearsConfig.FINALE_END;
	}

	/** 시전 위치에서 앞으로 뻗은 직선 구역의 대상 */
	private static List<LivingEntity> zone(Cast cast) {
		double reach = ShearsConfig.FINALE_RANGE;
		Box area = new Box(cast.origin, cast.origin).expand(reach + 2.0, 4.0, reach + 2.0);
		Vec3d forward = cast.forward;
		return Targets.find(cast.world, cast.owner, area, true).stream().filter(target -> {
			Vec3d to = target.getPos().subtract(cast.origin);
			double along = to.x * forward.x + to.z * forward.z;
			double aside = Math.abs(to.x * forward.z - to.z * forward.x);
			double half = target.getWidth() / 2.0;
			return ShearSkills.mayHit(cast.owner, target) && along > -0.5 && along <= reach + half
					&& aside <= ShearsConfig.FINALE_HALF_WIDTH + half && Math.abs(to.y) <= 3.0;
		}).toList();
	}

	private static boolean boss(LivingEntity target) {
		EntityType<?> type = target.getType();
		return type == EntityType.WITHER || type == EntityType.ENDER_DRAGON || type == EntityType.WARDEN
				|| type == EntityType.ELDER_GUARDIAN || type == KitchenBoss.MAD_CHEF
				|| type == FoodMonsters.type(FoodMonsters.Kind.PUMPKIN);
	}

	private static void gather(Cast cast) {
		Vec3d center = cast.origin.add(cast.forward.multiply(ShearsConfig.FINALE_GATHER));
		for (LivingEntity target : zone(cast)) {
			if (boss(target)) {
				continue;
			}
			Vec3d pull = new Vec3d(center.x - target.getX(), 0.0, center.z - target.getZ()).multiply(0.25);
			if (pull.length() > 0.6) {
				pull = pull.normalize().multiply(0.6);
			}
			target.setVelocity(pull.x, Math.min(target.getVelocity().y, 0.1), pull.z);
			target.velocityModified = true;
			if (cast.age % 3 == 0) {
				cast.world.spawnParticles(ShearSkills.EDGE, target.getX(), target.getBodyY(0.5), target.getZ(),
						3, 0.2, 0.3, 0.2, 0.0);
			}
		}
	}

	private static void strike(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		float damage = ShearsConfig.FINALE_DAMAGE
				+ ShearsConfig.GRAND_DAMAGE * KitchenEnchants.level(cast.shears, KitchenEnchants.GRAND_CUT);
		for (LivingEntity target : zone(cast)) {
			float multiplier = ShearSkills.multiplier(cast.shears, target);
			Strikes.weapon = cast.shears;
			boolean hit = ShearSkills.pierce(world, owner, target, GUILLOTINE, damage * multiplier);
			Strikes.weapon = null;
			if (!hit) {
				continue;
			}
			if (multiplier > 1.0F) {
				ShearSkills.finishing(world, owner, target);
			}
			if (target.isAlive()) {
				ShearSkills.bleed(world, owner, target);
				target.setVelocity(0.0, 0.25, 0.0);
				target.velocityModified = true;
				Stuns.stun(world, target, ShearsConfig.FINALE_STUN);
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ShearsConfig.FINALE_SLOW, 2));
			}
			ShearSkills.cross(world, target.getBoundingBox().getCenter(), cast.yaw, 0.9, 0);
		}
		Vec3d center = cast.origin.add(cast.forward.multiply(ShearsConfig.FINALE_GATHER)).add(0.0, 1.2, 0.0);
		ShearSkills.cross(world, center, cast.yaw, 3.2, 0);
		ShearSkills.cross(world, center.add(cast.forward.multiply(0.5)), cast.yaw, 2.4, 0);
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 14, 1.4, 0.6, 1.4, 0.0);
		ShearSkills.play(world, center, SoundEvents.ENTITY_SHEEP_SHEAR, 2.0F, 0.5F);
		ShearSkills.play(world, center, SoundEvents.ITEM_TRIDENT_THUNDER, 1.0F, 1.5F);
		ShearSkills.play(world, center, SoundEvents.BLOCK_ANVIL_LAND, 1.0F, 1.2F);
		HitFeel.shake(owner, 2.0F);
	}
}
