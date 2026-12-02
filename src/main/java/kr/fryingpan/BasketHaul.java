package kr.fryingpan;

import java.util.HashMap;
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
import net.minecraft.util.math.Vec3d;

/**
 * F: 대형 튀김 건지기. 바구니를 크게 한 번 휘둘러 내 주위의 적을 한꺼번에 위로 건져 올리고,
 * 그 자리에 뜨거운 기름 웅덩이를 남긴다. 기름 열기가 높을수록 세다.
 */
public final class BasketHaul {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d center;
		int batter;
		int age;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private BasketHaul() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(BasketHaul::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !BasketSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.FRY_BASKET);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.basket_press_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.FRY_BASKET, BasketConfig.PRESS_COOLDOWN
				- BasketConfig.PRESS_COOLDOWN_CUT * KitchenEnchants.level(stack, KitchenEnchants.DOUBLE_FRY));
		BasketSkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.center = BasketSkills.aimPoint(world, player, 0.0);
		cast.batter = BasketSkills.batter(player);
		CASTS.put(player.getUuid(), cast);
		BasketSkills.spendAll(player, stack);
		BasketSkills.refresh(player);
		BasketSkills.send(player, BasketAnim.HAUL);
		player.sendMessage(Text.translatable("message.fryingpan.basket_press").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BREWING_STAND_BREW, 1.2F, 0.6F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 솟기 전에 멈춘다. (재사용 대기는 그대로)
			if (owner.isRemoved() || owner.getWorld() != cast.world || !BasketSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				BasketSkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		Vec3d c = cast.center;
		if (age < BasketConfig.PRESS_DELAY) { // 땅이 끓어오르며 흔들린다.
			world.spawnParticles(ParticleTypes.BUBBLE_POP, c.x, c.y + 0.1, c.z, 4, BasketConfig.PRESS_RADIUS * 0.4, 0.05,
					BasketConfig.PRESS_RADIUS * 0.4, 0.0);
			world.spawnParticles(ParticleTypes.CLOUD, c.x, c.y + 0.2, c.z, 3 + age, 0.4, 0.1, 0.4, 0.04);
			if (age % 3 == 0) {
				ShearSkills.play(world, c, SoundEvents.BLOCK_BREWING_STAND_BREW, 0.7F, 0.7F + age * 0.06F);
			}
			return true;
		}
		erupt(cast);
		return false;
	}

	private static void erupt(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		Vec3d c = cast.center;
		float damage = BasketConfig.PRESS_DAMAGE + BasketConfig.PRESS_STEP * cast.batter
				+ BasketConfig.PRESS_BONUS * KitchenEnchants.level(stack, KitchenEnchants.DOUBLE_FRY);
		for (LivingEntity target : BasketSkills.around(world, owner, c, BasketConfig.PRESS_RADIUS)) {
			Stuns.free(target); // 띄워 올려야 하니 묶인 것을 푼다.
			if (!BasketSkills.gridDamage(world, owner, stack, target, damage) || !target.isAlive()) {
				continue;
			}
			Vec3d v = target.getVelocity();
			target.setVelocity(v.x, Math.max(v.y, BasketConfig.PRESS_LIFT), v.z);
			target.velocityModified = true;
			BasketSkills.addGrid(world, owner, stack, target, 2);
			Stuns.stunOnLanding(world, target, 1, BasketConfig.PRESS_STUN);
		}
		BasketSkills.addPool(world, owner, stack, c, BasketConfig.PRESS_RADIUS, BasketConfig.PRESS_POOL_TICKS);
		for (int i = 0; i < 6; i++) { // 솟구치는 기름과 김
			world.spawnParticles(ParticleTypes.CLOUD, c.x, c.y + i * 0.6, c.z, 14, 0.5, 0.2, 0.5, 0.15);
			world.spawnParticles(ParticleTypes.SMALL_FLAME, c.x, c.y + i * 0.6, c.z, 5, 0.7, 0.2, 0.7, 0.01);
		}
		world.spawnParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.4, c.z, 2, 1.2, 0.2, 1.2, 0.0);
		ShearSkills.play(world, c, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.8F, 1.5F);
		ShearSkills.play(world, c, SoundEvents.ENTITY_GENERIC_SPLASH, 1.4F, 0.7F);
		HitFeel.shake(owner, 1.2F);
	}
}
