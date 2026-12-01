package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * F: 오버드라이브 리퍼. 모터 리미터를 풀고 앞으로 돌진하며 지나가는 적을 갈아 끌고 가다가,
 * 돌진이 끝나면 전기톱을 크게 올려쳐 출혈을 터뜨리고 공중으로 띄운다.
 */
public final class ChainsawReaper {
	private static final int CARRY_MAX = 6;

	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		int age;
		Vec3d direction = Vec3d.ZERO;
		Vec3d last = Vec3d.ZERO;
		/** 돌진하며 끌고 가는 적과, 지금까지 벤 횟수 */
		final Map<LivingEntity, Integer> caught = new LinkedHashMap<>();
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private ChainsawReaper() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ChainsawReaper::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CASTS.values().forEach(ChainsawReaper::clear);
			CASTS.clear();
		});
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !ChainsawSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.ELECTRIC_CHAINSAW);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.chainsaw_reaper_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.ELECTRIC_CHAINSAW, ChainsawConfig.REAPER_COOLDOWN
				- ChainsawConfig.REAPER_COOLDOWN_CUT * KitchenEnchants.level(stack, KitchenEnchants.REAPER_MASTER));
		ChainsawSkills.cancel(player);
		player.stopUsingItem();
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		CASTS.put(player.getUuid(), cast);
		ChainsawSkills.refresh(player);
		ChainsawSkills.send(player, ChainsawAnim.REAPER);
		player.sendMessage(Text.translatable("message.fryingpan.chainsaw_reaper").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_GRINDSTONE_USE, 1.4F, 1.4F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 0.8F, 0.6F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 멈춘다.
			if (owner.isRemoved() || owner.getWorld() != cast.world || !ChainsawSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || owner.hasVehicle() || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				clear(cast);
				ElectricChainsawItem.setLook(cast.stack, ChainsawSkills.lookOf(owner, cast.stack));
				ChainsawSkills.refresh(owner);
			}
		}
	}

	private static void clear(Cast cast) {
		if (cast.age > ChainsawConfig.REV_TICKS && cast.age <= ChainsawConfig.REV_TICKS + ChainsawConfig.DASH_TICKS) {
			ChainsawSkills.toSelf(cast.owner, new ChainsawDashPayload(0, 0.0, 0.0));
		}
		cast.caught.clear();
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		int dashEnd = ChainsawConfig.REV_TICKS + ChainsawConfig.DASH_TICKS;
		if (age <= ChainsawConfig.REV_TICKS) { // 모터를 끝까지 돌린다.
			Vec3d tip = tip(owner, 1.6);
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, tip.x, tip.y, tip.z, 3, 0.25, 0.2, 0.25, 0.3);
			if (age % 3 == 0) {
				ShearSkills.play(world, owner.getPos(), SoundEvents.BLOCK_GRINDSTONE_USE, 0.9F, 1.3F + age * 0.08F);
			}
			if (age == ChainsawConfig.REV_TICKS) {
				cast.direction = Vec3d.fromPolar(0.0F, owner.getYaw());
				cast.last = owner.getPos();
				ChainsawSkills.toSelf(owner, new ChainsawDashPayload(ChainsawConfig.DASH_TICKS,
						cast.direction.x, cast.direction.z));
				ShearSkills.play(world, owner.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_2, 0.9F, 1.5F);
			}
		} else if (age <= dashEnd) {
			rush(cast, age - ChainsawConfig.REV_TICKS);
			if (age == dashEnd) {
				ChainsawSkills.toSelf(owner, new ChainsawDashPayload(0, 0.0, 0.0));
			}
		} else if (age == dashEnd + ChainsawConfig.FINISH_DELAY) {
			finish(cast);
			return false;
		}
		return true;
	}

	private static Vec3d tip(PlayerEntity owner, double ahead) {
		return owner.getEyePos().add(0.0, -0.5, 0.0).add(owner.getRotationVector().multiply(ahead));
	}

	/** 지나가는 적을 베고 앞으로 끌고 간다. */
	private static void rush(Cast cast, int step) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		owner.onLanding();
		Vec3d from = cast.last;
		Vec3d to = owner.getPos().add(cast.direction.multiply(ChainsawConfig.DASH_AHEAD));
		cast.last = owner.getPos();
		int stacks = ChainsawSkills.stacks(owner);
		boolean cut = step % ChainsawConfig.DASH_INTERVAL == 0;
		float damage = ChainsawConfig.DASH_DAMAGE + ChainsawConfig.DASH_STACK * stacks;
		for (LivingEntity target : Targets.find(world, owner,
				new Box(from, to).expand(ChainsawConfig.DASH_WIDTH + 1.0, 1.5, ChainsawConfig.DASH_WIDTH + 1.0), true)) {
			if (!ShearSkills.mayHit(owner, target) || target.getBoundingBox().maxY < owner.getY() - 0.5
					|| target.getBoundingBox().minY > owner.getY() + 2.5) {
				continue;
			}
			if (!cast.caught.containsKey(target)) {
				if (cast.caught.size() >= CARRY_MAX || PizzaSkills.flatDistance(target.getPos(), from, to)
						> ChainsawConfig.DASH_WIDTH + target.getWidth() / 2.0) {
					continue;
				}
				cast.caught.put(target, 0);
			}
		}
		List<LivingEntity> gone = new ArrayList<>();
		for (Map.Entry<LivingEntity, Integer> entry : cast.caught.entrySet()) {
			LivingEntity target = entry.getKey();
			if (!target.isAlive() || target.getWorld() != world) {
				gone.add(target);
				continue;
			}
			Vec3d at = target.getBoundingBox().getCenter();
			if (cut) {
				target.timeUntilRegen = 0;
				if (ChainsawSkills.slice(world, owner, cast.stack, target, damage)) {
					entry.setValue(entry.getValue() + 1);
					if (target.isAlive() && entry.getValue() % 3 == 1) {
						PizzaSkills.bleed(world, owner, target, 1);
					}
					world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.25, 0.3, 0.25, 0.5);
					world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 6, 0.25, 0.3, 0.25, 0.0);
					if (entry.getValue() % 2 == 1) {
						world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 4, 0.3, 0.3, 0.3, 0.4);
					}
				}
			}
			if (target.isAlive()) { // 톱날 앞에 붙들려 같이 끌려 간다.
				Vec3d want = owner.getPos().add(cast.direction.multiply(1.5));
				Vec3d pull = new Vec3d(want.x - target.getX(), 0.0, want.z - target.getZ());
				double speed = Math.min(ChainsawConfig.DASH_SPEED * 1.15, pull.length() * 0.7);
				Vec3d v = target.getVelocity();
				Vec3d dir = pull.lengthSquared() < 1.0E-6 ? Vec3d.ZERO : pull.normalize();
				target.setVelocity(dir.x * speed, Math.max(v.y, 0.0), dir.z * speed);
				target.velocityModified = true;
			}
		}
		gone.forEach(cast.caught::remove);
		if (cut) {
			Vec3d front = tip(owner, 1.8);
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, front.x, front.y, front.z, 5, 0.4, 0.3, 0.4, 0.5);
			ShearSkills.play(world, owner.getPos(), SoundEvents.BLOCK_GRINDSTONE_USE, 0.8F, 1.8F);
			if (!cast.caught.isEmpty()) {
				HitFeel.shake(owner, 0.4F);
			}
		}
	}

	/** 크게 올려 베어 출혈을 터뜨리고 공중으로 띄운다. */
	private static void finish(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		float damage = ChainsawConfig.FINISH_DAMAGE
				+ ChainsawConfig.REAPER_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.REAPER_MASTER);
		int bleed = ChainsawConfig.FINISH_BLEED
				+ ChainsawConfig.LACERATION_BLEED * KitchenEnchants.level(stack, KitchenEnchants.DEEP_LACERATION);
		List<LivingEntity> targets = new ArrayList<>(
				ShearSkills.front(world, owner, ChainsawConfig.FINISH_RANGE, ChainsawConfig.FINISH_ANGLE));
		for (LivingEntity target : cast.caught.keySet()) { // 끌고 온 적은 어디에 있든 맞는다.
			if (target.isAlive() && !targets.contains(target)
					&& target.squaredDistanceTo(owner) <= ChainsawConfig.FINISH_RANGE * ChainsawConfig.FINISH_RANGE) {
				targets.add(target);
			}
		}
		for (LivingEntity target : targets) {
			Stuns.free(target); // 띄워 올려야 하니 묶인 것을 푼다.
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, owner, stack, target, damage) || !target.isAlive()) {
				continue;
			}
			int stacks = CleaverBleed.stacks(target);
			if (stacks > 0) { // 쌓인 출혈이 한꺼번에 터진다.
				CleaverBleed.clear(target);
				CleaverBleed.damage(world, owner, target, ChainsawConfig.FINISH_BLEED_BURST * stacks);
			}
			if (!target.isAlive()) {
				continue;
			}
			PizzaSkills.bleed(world, owner, target, bleed);
			Vec3d away = target.getPos().subtract(owner.getPos());
			Strikes.knockback(world, owner, stack, target, ChainsawConfig.FINISH_KNOCKBACK, away.x, away.z);
			Vec3d v = target.getVelocity();
			target.setVelocity(v.x, Math.max(v.y, ChainsawConfig.FINISH_LIFT), v.z);
			target.velocityModified = true;
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 30, 0.35, 0.5, 0.35, 0.0);
		}
		ChainsawSkills.accelerate(owner, stack, 4);
		Vec3d front = tip(owner, 2.0);
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, front.x, front.y, front.z, 6, 1.0, 0.6, 1.0, 0.0);
		world.spawnParticles(ParticleTypes.CRIT, front.x, front.y + 0.4, front.z, 50, 0.9, 0.8, 0.9, 0.9);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, front.x, front.y + 0.3, front.z, 40, 0.9, 0.7, 0.9, 0.8);
		world.spawnParticles(ParticleTypes.EXPLOSION, front.x, front.y + 0.3, front.z, 2, 0.5, 0.3, 0.5, 0.0);
		ShearSkills.play(world, front, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.6F, 0.7F);
		ShearSkills.play(world, front, SoundEvents.BLOCK_ANVIL_LAND, 0.7F, 1.5F);
		ShearSkills.play(world, front, SoundEvents.BLOCK_GRINDSTONE_USE, 1.2F, 0.7F);
		HitFeel.shake(owner, 1.6F);
	}
}
