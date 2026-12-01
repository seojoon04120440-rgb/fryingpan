package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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

/** F: 도살장의 낚아채기. 주변의 적에게 사슬을 꽂아 띄운 뒤, 당겨 내려 지면에 내리꽂는다. */
public final class MeatHookFinale {
	static final RegistryKey<DamageType> SLAM =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("hook_slam"));

	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d origin;
		int age;
		final List<LivingEntity> hooked = new ArrayList<>();
	}

	/** 밀려난 다음에 기절시킬 대상 */
	private record Daze(LivingEntity target, int at) {
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();
	private static final Map<UUID, Integer> READY = new HashMap<>();
	private static final List<Daze> DAZES = new ArrayList<>();

	private MeatHookFinale() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(MeatHookFinale::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CASTS.values().forEach(cast -> ModelFlag.set(cast.stack, false));
			CASTS.clear();
			READY.clear();
			DAZES.clear();
		});
	}

	static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !MeatHookSkills.usable(player)
				|| TongsSkills.isHeld(player) || CASTS.containsKey(player.getUuid())) {
			return;
		}
		int now = world.getServer().getTicks();
		int ready = READY.getOrDefault(player.getUuid(), 0);
		// 서버를 다시 열면 틱이 0 부터라서, 터무니없이 먼 시각은 무시한다.
		if (now < ready && ready - now <= MeatHookConfig.FINALE_COOLDOWN) {
			player.sendMessage(Text.translatable("message.fryingpan.hook_finale_wait", (ready - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		List<LivingEntity> prey = around(world, player, player.getPos(), true);
		if (prey.isEmpty()) { // 낚아챌 적이 없으면 쿨타임을 쓰지 않는다.
			player.sendMessage(Text.translatable("message.fryingpan.hook_no_prey").formatted(Formatting.GRAY), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		int cooldown = MeatHookConfig.FINALE_COOLDOWN
				- MeatHookConfig.SLAUGHTER_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.SLAUGHTERHOUSE);
		READY.put(player.getUuid(), now + cooldown);
		SkillCooldowns.start(player, FryingPanMod.MEAT_HOOK, cooldown, true);
		MeatHookSkills.cancel(player);
		player.stopUsingItem();

		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.origin = player.getPos();
		cast.hooked.addAll(prey);
		CASTS.put(player.getUuid(), cast);
		ModelFlag.set(stack, true);
		MeatHookSkills.send(player, MeatHookAnim.ULT);
		player.sendMessage(Text.translatable("message.fryingpan.hook_finale").formatted(Formatting.DARK_RED), true);
		ShearSkills.play(world, cast.origin, SoundEvents.ITEM_TRIDENT_RETURN, 1.5F, 0.5F);
		ShearSkills.play(world, cast.origin, SoundEvents.BLOCK_CHAIN_BREAK, 1.5F, 0.5F);
		int slot = 1;
		for (LivingEntity target : prey) {
			MeatHookSkills.mark(world, player, target);
			Vec3d at = target.getBoundingBox().getCenter();
			MeatHookSkills.chain(player, slot++, target.getId(), at, MeatHookConfig.FINALE_SLAM
					+ MeatHookConfig.FINALE_SLAM_LIMIT + 2, true);
			world.spawnParticles(MeatHookSkills.BLOOD, at.x, at.y, at.z, 16, 0.25, 0.35, 0.25, 0.0);
			if (!MeatHookSkills.boss(target)) {
				target.stopRiding();
				Stuns.free(target);
				target.setVelocity(0.0, MeatHookConfig.FINALE_LAUNCH, 0.0);
				target.velocityModified = true;
				target.onLanding();
			}
		}
	}

	/** center 둘레 반경 안의 대상 */
	private static List<LivingEntity> around(ServerWorld world, PlayerEntity player, Vec3d center, boolean needSight) {
		double radius = MeatHookConfig.FINALE_RADIUS;
		Box area = new Box(center, center).expand(radius + 1.0, 5.0, radius + 1.0);
		return Targets.find(world, player, area, needSight).stream().filter(target -> {
			double x = target.getX() - center.x;
			double z = target.getZ() - center.z;
			double reach = radius + target.getWidth() / 2.0;
			return ShearSkills.mayHit(player, target) && x * x + z * z <= reach * reach
					&& Math.abs(target.getY() - center.y) <= 4.5;
		}).toList();
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != cast.world
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				end(cast);
			}
		}
		for (Daze daze : List.copyOf(DAZES)) {
			if (now >= daze.at()) {
				DAZES.remove(daze);
				if (daze.target().isAlive() && daze.target().getWorld() instanceof ServerWorld world) {
					Stuns.stun(world, daze.target(), MeatHookConfig.FINALE_STUN);
				}
			}
		}
	}

	private static void end(Cast cast) {
		for (int slot = 1; slot <= cast.hooked.size(); slot++) {
			MeatHookSkills.chain(cast.owner, slot, -1, cast.origin, 0, true);
		}
		ModelFlag.set(cast.stack, false);
		CASTS.remove(cast.owner.getUuid(), cast);
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		boolean grounded = true;
		for (LivingEntity target : cast.hooked) {
			if (!target.isAlive() || target.getWorld() != cast.world || MeatHookSkills.boss(target)) {
				continue;
			}
			target.onLanding(); // 띄우고 내리꽂는 동안의 낙하 피해는 없다. (피해는 충격파로)
			if (age < MeatHookConfig.FINALE_SLAM) {
				if (!(target instanceof PlayerEntity)) { // 걸어서 빠져나가지 못한다.
					target.setVelocity(0.0, target.getVelocity().y, 0.0);
				}
			} else if (age == MeatHookConfig.FINALE_SLAM) {
				target.setVelocity(0.0, -MeatHookConfig.FINALE_SLAM_SPEED, 0.0);
				target.velocityModified = true;
			}
			grounded &= target.isOnGround();
		}
		if (age == MeatHookConfig.FINALE_SLAM) {
			ShearSkills.play(cast.world, cast.origin, SoundEvents.BLOCK_CHAIN_HIT, 1.5F, 0.5F);
		}
		if (age < MeatHookConfig.FINALE_SLAM + 2
				|| !grounded && age < MeatHookConfig.FINALE_SLAM + MeatHookConfig.FINALE_SLAM_LIMIT) {
			return true;
		}
		impact(cast);
		return false;
	}

	private static void impact(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		float pierce = MeatHookConfig.FINALE_PIERCE
				+ MeatHookConfig.SLAUGHTER_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.SLAUGHTERHOUSE);
		Set<LivingEntity> victims = new LinkedHashSet<>(around(world, owner, cast.origin, false));
		cast.hooked.stream().filter(target -> target.isAlive() && target.getWorld() == world).forEach(victims::add);
		int now = world.getServer().getTicks();
		for (LivingEntity target : victims) {
			target.onLanding();
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, owner, stack, target, MeatHookConfig.FINALE_DAMAGE)) {
				continue;
			}
			if (target.isAlive()) {
				Strikes.weapon = stack;
				ShearSkills.pierce(world, owner, target, SLAM, pierce);
				Strikes.weapon = null;
			}
			Vec3d at = target.getPos();
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.2, at.z, 24, 0.35, 0.1, 0.35, 0.7);
			world.spawnParticles(MeatHookSkills.BLOOD, at.x, at.y + 0.3, at.z, 14, 0.4, 0.15, 0.4, 0.0);
			if (target.isAlive()) {
				MeatHookSkills.mark(world, owner, target);
				Strikes.knockback(world, owner, stack, target, MeatHookConfig.FINALE_KNOCKBACK,
						target.getX() - cast.origin.x, target.getZ() - cast.origin.z);
				target.addVelocity(0.0, 0.2, 0.0);
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, MeatHookConfig.FINALE_SLOW, 2));
				DAZES.add(new Daze(target, now + MeatHookConfig.FINALE_STUN_DELAY));
			}
		}
		Vec3d center = cast.origin;
		for (int ring = 1; ring <= 6; ring++) { // 붉은 충격파
			int points = ring * 14;
			for (int i = 0; i < points; i++) {
				double angle = Math.PI * 2.0 * i / points;
				world.spawnParticles(MeatHookSkills.BLOOD, center.x + Math.cos(angle) * ring, center.y + 0.15,
						center.z + Math.sin(angle) * ring, 1, 0.05, 0.02, 0.05, 0.0);
			}
		}
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.5, center.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(ParticleTypes.CLOUD, center.x, center.y + 0.2, center.z, 60, 2.5, 0.1, 2.5, 0.05);
		ShearSkills.play(world, center, SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY, 1.5F, 0.8F);
		ShearSkills.play(world, center, SoundEvents.BLOCK_ANVIL_LAND, 1.2F, 0.5F);
		ShearSkills.play(world, center, SoundEvents.BLOCK_CHAIN_BREAK, 1.5F, 0.6F);
		HitFeel.shake(owner, 2.4F);
	}
}
