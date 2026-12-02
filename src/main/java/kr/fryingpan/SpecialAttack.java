package kr.fryingpan;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/** F 특수공격 "지글지글 대강타": 뛰어올라 달궈진 팬으로 바닥을 내려찍는다. */
final class SpecialAttack {
	private static final int DIVE_AT = 8;
	private static final int TIMEOUT = 40;
	private static final int FALL_GRACE = 10;

	private static final class Slam {
		int age;
		boolean leftGround;
		int graceLeft = -1; // 0 이상이면 타격이 끝났고 낙하 보호만 남은 상태
	}

	private static final Map<UUID, Slam> ACTIVE = new HashMap<>();
	private static final Map<UUID, Integer> READY_AT = new HashMap<>();

	private SpecialAttack() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SpecialAttack::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(source.isOf(DamageTypes.FALL) && ACTIVE.containsKey(entity.getUuid())));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ACTIVE.clear();
			READY_AT.clear();
		});
	}

	static void tryStart(ServerPlayerEntity player) {
		if (!player.isAlive() || player.isSpectator() || player.hasVehicle()
				|| !player.getMainHandStack().isOf(FryingPanMod.FRYING_PAN)
				|| ACTIVE.containsKey(player.getUuid())) {
			return;
		}
		int now = player.getServer().getTicks();
		int readyAt = READY_AT.getOrDefault(player.getUuid(), 0);
		if (now < readyAt) {
			int seconds = (readyAt - now + 19) / 20;
			player.sendMessage(Text.translatable("message.fryingpan.cooldown", seconds)
					.formatted(Formatting.RED), true);
			return;
		}
		READY_AT.put(player.getUuid(), now + PanConfig.SPECIAL_COOLDOWN);
		SkillCooldowns.start(player, FryingPanMod.FRYING_PAN, PanConfig.SPECIAL_COOLDOWN);
		ACTIVE.put(player.getUuid(), new Slam());

		player.stopUsingItem();
		KitchenMotion.send(player, KitchenMotion.PAN_RISE);
		Vec3d look = player.getRotationVector(0.0F, player.getYaw());
		launch(player, look.x * 0.7, 0.9, look.z * 0.7);
		play(player, SoundEvents.ITEM_FIRECHARGE_USE, 1.0F, 0.8F);
		player.sendMessage(Text.translatable("message.fryingpan.special").formatted(Formatting.GOLD), true);
	}

	private static void tick(MinecraftServer server) {
		Iterator<Map.Entry<UUID, Slam>> iterator = ACTIVE.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<UUID, Slam> entry = iterator.next();
			Slam slam = entry.getValue();
			ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
			if (player == null || !player.isAlive() || player.isSpectator()) {
				iterator.remove();
				continue;
			}
			player.onLanding(); // 누적 낙하 거리 초기화
			if (slam.graceLeft >= 0) {
				if (slam.graceLeft-- == 0) {
					iterator.remove();
				}
				continue;
			}

			slam.age++;
			slam.leftGround |= !player.isOnGround();
			ServerWorld world = player.getServerWorld();
			world.spawnParticles(ParticleTypes.FLAME,
					player.getX(), player.getY() + 1.0, player.getZ(), 6, 0.35, 0.35, 0.35, 0.02);

			if (slam.age == DIVE_AT && !player.isOnGround()) {
				Vec3d look = player.getRotationVector(0.0F, player.getYaw());
				player.swingHand(Hand.MAIN_HAND, true); // 내려찍기 모션
				KitchenMotion.send(player, KitchenMotion.PAN_CRASH);
				launch(player, look.x * 0.45, -1.5, look.z * 0.45);
			}

			boolean landed = slam.leftGround && slam.age >= 3 && player.isOnGround();
			boolean neverJumped = !slam.leftGround && slam.age >= 20;
			if (landed || neverJumped || slam.age >= TIMEOUT) {
				if (slam.age < DIVE_AT || !slam.leftGround) {
					player.swingHand(Hand.MAIN_HAND, true);
					KitchenMotion.send(player, KitchenMotion.PAN_CRASH);
				}
				impact(world, player);
				slam.graceLeft = FALL_GRACE;
			}
		}
	}

	private static void impact(ServerWorld world, ServerPlayerEntity player) {
		double x = player.getX();
		double y = player.getY();
		double z = player.getZ();
		ItemStack weapon = player.getMainHandStack().isOf(FryingPanMod.FRYING_PAN)
				? player.getMainHandStack() : ItemStack.EMPTY; // 공중에서 무기를 바꾸면 인챈트는 빠진다
		int sizzle = KitchenEnchants.level(weapon, KitchenEnchants.SIZZLE);
		double radius = PanConfig.SPECIAL_RADIUS + PanConfig.SIZZLE_RADIUS * sizzle;

		play(player, SoundEvents.BLOCK_ANVIL_LAND, 1.0F, 0.7F);
		play(player, SoundEvents.BLOCK_BELL_USE, 2.0F, 0.6F);
		play(player, SoundEvents.ITEM_FIRECHARGE_USE, 1.0F, 0.6F);
		world.spawnParticles(ParticleTypes.EXPLOSION, x, y + 0.5, z, 3, 0.8, 0.2, 0.8, 0.0);
		world.spawnParticles(ParticleTypes.LAVA, x, y + 0.2, z, 24, 1.2, 0.1, 1.2, 0.0);
		for (double r = 1.5; r <= radius; r += 1.75) {
			for (int i = 0; i < 20; i++) {
				double angle = Math.PI * 2 * i / 20;
				world.spawnParticles(ParticleTypes.FLAME,
						x + Math.cos(angle) * r, y + 0.15, z + Math.sin(angle) * r, 3, 0.15, 0.05, 0.15, 0.03);
			}
		}

		for (LivingEntity target : Targets.find(world, player, player.getBoundingBox().expand(radius, 2.0, radius), true)) {
			if (target.squaredDistanceTo(player) > radius * radius) {
				continue;
			}
			// 피해가 막히면(PVP 꺼짐 등) 불과 넉백도 주지 않는다.
			if (Strikes.hit(world, player, weapon, target, PanConfig.SPECIAL_DAMAGE)) {
				Vec3d away = new Vec3d(target.getX() - x, 0.0, target.getZ() - z).normalize();
				target.addVelocity(away.x * 0.7, 0.65, away.z * 0.7);
				target.velocityModified = true;
				target.setOnFireFor(PanConfig.SPECIAL_BURN_SECONDS + PanConfig.SIZZLE_BURN_SECONDS * sizzle);
			}
		}
	}

	private static void launch(ServerPlayerEntity player, double x, double y, double z) {
		player.setVelocity(x, y, z);
		player.velocityModified = true;
	}

	private static void play(ServerPlayerEntity player, net.minecraft.sound.SoundEvent sound, float volume, float pitch) {
		player.getServerWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
				sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
