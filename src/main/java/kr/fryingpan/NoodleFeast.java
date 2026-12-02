package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
 * F: 밀가루 과다 섭취. 샷을 원샷하고 8초 동안 나와 가까운 동료가 함께 날뛰듯 빨라지고(신속 II, 성급함 II, 점프 강화),
 * 내 밀가루은 끝까지 차 있다. 끝나면 밀가루 크래시로 잠깐 느려지고 약해진다.
 */
public final class NoodleFeast {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		int age;
		int duration;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private NoodleFeast() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(NoodleFeast::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	static void clear() {
		CASTS.clear();
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !NoodleSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.NOODLE_MAKER);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.noodle_feast_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		int pasta = KitchenEnchants.level(stack, KitchenEnchants.PASTA_MASTER);
		SkillCooldowns.start(player, FryingPanMod.NOODLE_MAKER,
				NoodleConfig.FEAST_COOLDOWN - NoodleConfig.PASTA_COOLDOWN_CUT * pasta);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.duration = NoodleConfig.FEAST_TICKS + NoodleConfig.PASTA_TICKS * pasta;
		CASTS.put(player.getUuid(), cast);
		NoodleSkills.setFlour(player, stack, NoodleSkills.maxFlour(stack));
		NoodleSkills.refresh(player);
		for (PlayerEntity other : world.getPlayers()) { // 가까운 동료도 함께 마신다.
			if (other == player || other.isSpectator() || other.squaredDistanceTo(player)
					> NoodleConfig.FEAST_RADIUS * NoodleConfig.FEAST_RADIUS) {
				continue;
			}
			buff(other, cast.duration);
			world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, other.getX(), other.getBodyY(0.6), other.getZ(), 8, 0.4, 0.5, 0.4, 0.0);
		}
		buff(player, cast.duration);
		NoodleSkills.send(player, NoodleAnim.FEAST);
		player.sendMessage(Text.translatable("message.fryingpan.noodle_feast").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_GENERIC_DRINK, 1.0F, 0.8F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_BURP, 1.0F, 1.2F);
		world.spawnParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.8, 0.6, 0.8, 0.12);
	}

	private static void buff(PlayerEntity target, int ticks) {
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, ticks, 0, false, true, true));
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, ticks, 0, false, true, false));
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, ticks, 0, false, true, false));
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != cast.world) {
				CASTS.remove(owner.getUuid(), cast);
				continue;
			}
			int age = ++cast.age;
			ServerWorld world = cast.world;
			if (age % 5 == 0) { // 밀가루이 몸에서 튀어 나온다.
				world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, owner.getX(), owner.getY() + 1.0, owner.getZ(), 4, 0.4, 0.6, 0.4, 0.2);
			}
			if (age % 20 == 0 && NoodleSkills.usable(owner)) { // 끝까지 찬 상태를 유지한다.
				NoodleSkills.setFlour(owner, cast.stack, NoodleSkills.maxFlour(cast.stack));
			}
			if (age >= cast.duration) {
				CASTS.remove(owner.getUuid(), cast);
				NoodleSkills.setFlour(owner, cast.stack, 0);
				NoodleSkills.refresh(owner);
				owner.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, NoodleConfig.CRASH_TICKS, 0));
				owner.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, NoodleConfig.CRASH_TICKS, 0));
				ShearSkills.play(world, owner.getPos(), SoundEvents.ENTITY_PLAYER_BREATH, 1.0F, 0.7F);
			}
		}
	}
}
