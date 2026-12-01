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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * F: 안전밸브 해제. 압력을 끝까지 채우고 밸브를 떨며 버티다가, 폭주한 증기를 사방으로 터뜨려
 * 주변 적을 띄우고 태운다. 쓰고 나면 압력을 빼느라 잠시 느려진다.
 */
public final class PressureOverdrive {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		int age;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private PressureOverdrive() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PressureOverdrive::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !PressureSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.PRESSURE_COOKER);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.pressure_overdrive_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.PRESSURE_COOKER, PressureConfig.OVERDRIVE_COOLDOWN
				- PressureConfig.OVERRIDE_COOLDOWN_CUT * KitchenEnchants.level(stack, KitchenEnchants.SAFETY_OVERRIDE));
		PressureSkills.cancel(player);
		player.stopUsingItem();
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		CASTS.put(player.getUuid(), cast);
		PressureSkills.setPressure(player, stack, PressureSkills.maxPressure(stack));
		PressureSkills.refresh(player);
		PressureSkills.send(player, PressureAnim.OVERDRIVE);
		player.sendMessage(Text.translatable("message.fryingpan.pressure_overdrive").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_FIRE_EXTINGUISH, 1.2F, 0.6F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 터지기 전에 멈춘다. (재사용 대기는 그대로)
			if (owner.isRemoved() || owner.getWorld() != cast.world || !PressureSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || owner.hasVehicle() || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				PressureCookerItem.setLook(cast.stack, PressureSkills.lookOf(owner, cast.stack));
				PressureSkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		if (age < PressureConfig.OVERDRIVE_DELAY) { // 밸브가 떨리며 증기가 새어 나온다.
			Vec3d vent = PressureSkills.vent(owner);
			world.spawnParticles(ParticleTypes.CLOUD, vent.x, vent.y + 0.3, vent.z, 2 + age / 3, 0.15, 0.15, 0.15, 0.06);
			world.spawnParticles(ParticleTypes.SMALL_FLAME, owner.getX(), owner.getY() + 0.2, owner.getZ(), 2, 0.7, 0.05, 0.7, 0.01);
			if (age % 3 == 0) {
				ShearSkills.play(world, owner.getPos(), SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.6F, 0.8F + age * 0.05F);
			}
			return true;
		}
		detonate(cast);
		return false;
	}

	private static void detonate(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		int pressure = PressureSkills.pressure(owner);
		float damage = PressureConfig.OVERDRIVE_DAMAGE + PressureConfig.OVERDRIVE_STEP * pressure
				+ PressureConfig.OVERRIDE_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.SAFETY_OVERRIDE);
		double r = PressureConfig.OVERDRIVE_RADIUS;
		Box area = owner.getBoundingBox().expand(r, 2.0, r);
		for (LivingEntity target : Targets.find(world, owner, area, false)) {
			if (!ShearSkills.mayHit(owner, target) || target.distanceTo(owner) > r) {
				continue;
			}
			Stuns.free(target); // 띄워 올려야 하니 묶인 것을 푼다.
			if (!PressureSkills.steam(world, owner, stack, target, damage) || !target.isAlive()) {
				continue;
			}
			Vec3d away = target.getPos().subtract(owner.getPos());
			Strikes.knockback(world, owner, stack, target, 0.6, away.x, away.z);
			Vec3d v = target.getVelocity();
			target.setVelocity(v.x, Math.max(v.y, PressureConfig.OVERDRIVE_LIFT), v.z);
			target.velocityModified = true;
			target.setOnFireFor((float) PressureConfig.OVERDRIVE_FIRE);
			Stuns.stunOnLanding(world, target, 1, PressureConfig.OVERDRIVE_STUN);
		}
		Vec3d at = owner.getPos().add(0.0, 0.8, 0.0);
		world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 3, r * 0.3, 0.3, r * 0.3, 0.0);
		world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 120, r * 0.35, 0.5, r * 0.35, 0.4);
		world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 40, r * 0.3, 0.4, r * 0.3, 0.2);
		ShearSkills.play(world, at, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.9F, 1.3F);
		ShearSkills.play(world, at, SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, 1.4F, 0.6F);
		HitFeel.shake(owner, 1.6F);
		PressureSkills.setPressure(owner, stack, 0);
		owner.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, PressureConfig.VENT_SLOW_TICKS, 1));
	}
}
