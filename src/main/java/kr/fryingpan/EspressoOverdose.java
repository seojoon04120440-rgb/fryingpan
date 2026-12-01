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
 * F: 카페인 과다 섭취. 샷을 원샷하고 8초 동안 나와 가까운 동료가 함께 날뛰듯 빨라지고(신속 II, 성급함 II, 점프 강화),
 * 내 카페인은 끝까지 차 있다. 끝나면 카페인 크래시로 잠깐 느려지고 약해진다.
 */
public final class EspressoOverdose {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		int age;
		int duration;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private EspressoOverdose() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(EspressoOverdose::tick);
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
		if (!(player.getWorld() instanceof ServerWorld world) || !EspressoSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.ESPRESSO_MACHINE);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.espresso_overdose_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		int barista = KitchenEnchants.level(stack, KitchenEnchants.BARISTA_MASTER);
		SkillCooldowns.start(player, FryingPanMod.ESPRESSO_MACHINE,
				EspressoConfig.OVERDOSE_COOLDOWN - EspressoConfig.BARISTA_COOLDOWN_CUT * barista);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.duration = EspressoConfig.OVERDOSE_TICKS + EspressoConfig.BARISTA_TICKS * barista;
		CASTS.put(player.getUuid(), cast);
		EspressoSkills.setCaffeine(player, stack, EspressoSkills.maxCaffeine(stack));
		EspressoSkills.refresh(player);
		for (PlayerEntity other : world.getPlayers()) { // 가까운 동료도 함께 마신다.
			if (other == player || other.isSpectator() || other.squaredDistanceTo(player)
					> EspressoConfig.OVERDOSE_RADIUS * EspressoConfig.OVERDOSE_RADIUS) {
				continue;
			}
			buff(other, cast.duration);
			world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, other.getX(), other.getBodyY(0.6), other.getZ(), 8, 0.4, 0.5, 0.4, 0.0);
		}
		buff(player, cast.duration);
		EspressoSkills.send(player, EspressoAnim.OVERDOSE);
		player.sendMessage(Text.translatable("message.fryingpan.espresso_overdose").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_GENERIC_DRINK, 1.0F, 0.8F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_BURP, 1.0F, 1.2F);
		world.spawnParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.8, 0.6, 0.8, 0.12);
	}

	private static void buff(PlayerEntity target, int ticks) {
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, ticks, 1, false, true, true));
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, ticks, 1, false, true, false));
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, ticks, 0, false, true, false));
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
			if (age % 5 == 0) { // 카페인이 몸에서 튀어 나온다.
				world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, owner.getX(), owner.getY() + 1.0, owner.getZ(), 4, 0.4, 0.6, 0.4, 0.2);
			}
			if (age % 20 == 0 && EspressoSkills.usable(owner)) { // 끝까지 찬 상태를 유지한다.
				EspressoSkills.setCaffeine(owner, cast.stack, EspressoSkills.maxCaffeine(cast.stack));
			}
			if (age >= cast.duration) {
				CASTS.remove(owner.getUuid(), cast);
				EspressoSkills.setCaffeine(owner, cast.stack, 0);
				EspressoSkills.refresh(owner);
				owner.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, EspressoConfig.CRASH_TICKS, 0));
				owner.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, EspressoConfig.CRASH_TICKS, 0));
				ShearSkills.play(world, owner.getPos(), SoundEvents.ENTITY_PLAYER_BREATH, 1.0F, 0.7F);
			}
		}
	}
}
