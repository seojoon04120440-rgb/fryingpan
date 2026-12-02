package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

/**
 * F: 달인의 난도질. 앞으로 돌진해 십자로 쉬지 않고 썰다가, X자로 크게 베어 마무리한다.
 * 마무리 때 쌓인 출혈이 한꺼번에 터진다.
 */
public final class CarverFlurry {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d dir;
		int age;
		int slashes;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private CarverFlurry() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(CarverFlurry::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !CarverSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.CHEF_CARVER);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.carver_flurry_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.CHEF_CARVER, CarverConfig.FLURRY_COOLDOWN
				- CarverConfig.MASTER_COOLDOWN_CUT * KitchenEnchants.level(stack, KitchenEnchants.MASTER_FINISH));
		CarverSkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		Vec3d look = player.getRotationVector();
		cast.dir = new Vec3d(look.x, 0.0, look.z).normalize();
		CASTS.put(player.getUuid(), cast);
		CarverSkills.send(player, CarverAnim.FLURRY);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, CarverConfig.FINISH_AT, 3, false, false, false));
		player.sendMessage(Text.translatable("message.fryingpan.carver_flurry").formatted(Formatting.AQUA, Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 0.9F, 1.6F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 멈춘다. (재사용 대기는 그대로)
			if (owner.isRemoved() || owner.getWorld() != cast.world || !CarverSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		if (age <= CarverConfig.DASH_TICKS) { // 몸을 던지듯 앞으로 파고든다. 적이 코앞이면 거기서 멈춘다.
			Vec3d v = owner.getVelocity();
			if (!ShearSkills.front(world, owner, 1.6, 70.0).isEmpty()) {
				owner.setVelocity(0.0, v.y, 0.0);
				owner.velocityModified = true;
				return true;
			}
			owner.setVelocity(cast.dir.x * CarverConfig.DASH_SPEED, v.y, cast.dir.z * CarverConfig.DASH_SPEED);
			owner.velocityModified = true;
			Vec3d at = owner.getPos().add(0.0, 0.9, 0.0);
			world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 2, 0.2, 0.3, 0.2, 0.02);
			return true;
		}
		if (age >= CarverConfig.FLURRY_START && age < CarverConfig.FINISH_AT
				&& (age - CarverConfig.FLURRY_START) % CarverConfig.FLURRY_EVERY == 0
				&& cast.slashes < CarverConfig.FLURRY_SLASHES) {
			flurry(cast);
		}
		if (age >= CarverConfig.FINISH_AT) {
			finish(cast);
			return false;
		}
		return true;
	}

	private static void flurry(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		boolean mirrored = cast.slashes % 2 == 1;
		cast.slashes++;
		boolean hit = false;
		for (LivingEntity target : ShearSkills.front(world, owner, CarverConfig.FLURRY_RANGE, 120.0)) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, owner, cast.stack, target, CarverConfig.FLURRY_DAMAGE
					+ CarverConfig.KEEN_GRAIN * KitchenEnchants.level(cast.stack, KitchenEnchants.KEEN_GRAIN))) {
				continue;
			}
			hit = true;
			if (target.isAlive()) {
				CarverSkills.addBleed(world, owner, cast.stack, target, 1);
				Vec3d v = target.getVelocity(); // 제자리에 붙들려 썰린다.
				target.setVelocity(v.x * 0.2, Math.max(v.y, 0.05), v.z * 0.2);
				target.velocityModified = true;
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 3, 0.25, 0.3, 0.25, 0.3);
		}
		CarverSkills.cross(world, owner, mirrored, CarverConfig.FLURRY_RANGE - 0.4, true);
		if (hit) {
			Vec3d at = owner.getEyePos().add(owner.getRotationVector().multiply(2.5));
			ShearSkills.play(world, at, SoundEvents.BLOCK_CHAIN_HIT, 0.7F, 1.4F + (cast.slashes % 4) * 0.15F);
			ShearSkills.play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6F, 1.8F);
			HitFeel.shake(owner, 0.3F);
		}
	}

	private static void finish(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		CarverSkills.send(owner, CarverAnim.FINISH);
		float damage = CarverConfig.FINISH_DAMAGE
				+ CarverConfig.MASTER_FINISH * KitchenEnchants.level(stack, KitchenEnchants.MASTER_FINISH);
		boolean any = false;
		for (LivingEntity target : ShearSkills.front(world, owner, CarverConfig.FINISH_RANGE, 150.0)) {
			Stuns.free(target);
			target.timeUntilRegen = 0;
			int bleeding = CarverSkills.takeBleed(target);
			if (!Strikes.hit(world, owner, stack, target, damage)) {
				continue;
			}
			any = true;
			if (!target.isAlive()) {
				continue;
			}
			if (bleeding > 0) { // 쌓인 출혈이 한꺼번에 터진다.
				CarverSkills.cut(world, owner, stack, target, bleeding * CarverConfig.BURST_PER_BLEED);
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 6 + bleeding * 3, 0.3, 0.4, 0.3, 0.0);
			}
			Stuns.stunOnLanding(world, target, 1, CarverConfig.FINISH_STUN);
		}
		Vec3d look = owner.getRotationVector();
		Vec3d mid = owner.getEyePos().add(look.multiply(CarverConfig.FINISH_RANGE - 1.2)).add(0.0, -0.3, 0.0);
		Vec3d right = look.crossProduct(new Vec3d(0.0, 1.0, 0.0)).normalize();
		Vec3d up = right.crossProduct(look).normalize();
		for (int i = -7; i <= 7; i++) { // 커다란 X
			double f = i / 7.0;
			Vec3d a = mid.add(right.multiply(f * 2.4)).add(up.multiply(f * 1.8));
			Vec3d b = mid.add(right.multiply(f * 2.4)).add(up.multiply(-f * 1.8));
			world.spawnParticles(ParticleTypes.END_ROD, a.x, a.y, a.z, 1, 0.02, 0.02, 0.02, 0.0);
			world.spawnParticles(ParticleTypes.END_ROD, b.x, b.y, b.z, 1, 0.02, 0.02, 0.02, 0.0);
		}
		world.spawnParticles(ParticleTypes.FLASH, mid.x, mid.y, mid.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, mid.x, mid.y, mid.z, 3, 0.8, 0.5, 0.8, 0.0);
		ShearSkills.play(world, mid, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.2F, 0.8F);
		ShearSkills.play(world, mid, SoundEvents.BLOCK_ANVIL_LAND, 0.5F, 1.8F);
		ShearSkills.play(world, mid, SoundEvents.ITEM_TRIDENT_THUNDER, 0.4F, 2.0F);
		HitFeel.shake(owner, any ? 1.1F : 0.5F);
	}
}
