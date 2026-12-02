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
 * F: 와플 압착 프레스. 와플 아이언를 땅에 꽂으면 조준한 자리 밑에서 끓던 와플 반죽이 기둥으로 솟구쳐
 * 적을 공중으로 띄우고, 그 자리에 끓는 웅덩이를 남긴다. 담아 둔 반죽이 많을수록 세다.
 */
public final class WafflePress {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d center;
		int batter;
		int age;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private WafflePress() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WafflePress::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !WaffleSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.WAFFLE_IRON);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.waffle_press_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.WAFFLE_IRON, WaffleConfig.PRESS_COOLDOWN
				- WaffleConfig.PRESS_COOLDOWN_CUT * KitchenEnchants.level(stack, KitchenEnchants.HEAVY_PRESS));
		WaffleSkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.center = WaffleSkills.aimPoint(world, player, WaffleConfig.PRESS_RANGE);
		cast.batter = WaffleSkills.batter(player);
		CASTS.put(player.getUuid(), cast);
		WaffleSkills.spendAll(player, stack);
		WaffleSkills.refresh(player);
		WaffleSkills.send(player, WaffleAnim.PRESS);
		player.sendMessage(Text.translatable("message.fryingpan.waffle_press").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BREWING_STAND_BREW, 1.2F, 0.6F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 솟기 전에 멈춘다. (재사용 대기는 그대로)
			if (owner.isRemoved() || owner.getWorld() != cast.world || !WaffleSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				WaffleSkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		Vec3d c = cast.center;
		if (age < WaffleConfig.PRESS_DELAY) { // 땅이 끓어오르며 흔들린다.
			world.spawnParticles(ParticleTypes.BUBBLE_POP, c.x, c.y + 0.1, c.z, 6, WaffleConfig.PRESS_RADIUS * 0.4, 0.05,
					WaffleConfig.PRESS_RADIUS * 0.4, 0.0);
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
		float damage = WaffleConfig.PRESS_DAMAGE + WaffleConfig.PRESS_STEP * cast.batter
				+ WaffleConfig.PRESS_BONUS * KitchenEnchants.level(stack, KitchenEnchants.HEAVY_PRESS);
		for (LivingEntity target : WaffleSkills.around(world, owner, c, WaffleConfig.PRESS_RADIUS)) {
			Stuns.free(target); // 띄워 올려야 하니 묶인 것을 푼다.
			if (!WaffleSkills.gridDamage(world, owner, stack, target, damage) || !target.isAlive()) {
				continue;
			}
			Vec3d v = target.getVelocity();
			target.setVelocity(v.x, Math.max(v.y, WaffleConfig.PRESS_LIFT), v.z);
			target.velocityModified = true;
			WaffleSkills.addGrid(world, owner, stack, target, 2);
			Stuns.stunOnLanding(world, target, 1, WaffleConfig.PRESS_STUN);
		}
		WaffleSkills.addPool(world, owner, stack, c, WaffleConfig.PRESS_RADIUS, WaffleConfig.PRESS_POOL_TICKS);
		for (int i = 0; i < 10; i++) { // 솟구치는 기둥
			world.spawnParticles(ParticleTypes.CLOUD, c.x, c.y + i * 0.6, c.z, 14, 0.5, 0.2, 0.5, 0.15);
			world.spawnParticles(ParticleTypes.FALLING_HONEY, c.x, c.y + i * 0.6, c.z, 8, 0.7, 0.2, 0.7, 0.0);
		}
		world.spawnParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.4, c.z, 2, 1.2, 0.2, 1.2, 0.0);
		ShearSkills.play(world, c, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.8F, 1.5F);
		ShearSkills.play(world, c, SoundEvents.ENTITY_GENERIC_SPLASH, 1.4F, 0.7F);
		HitFeel.shake(owner, 1.2F);
	}
}
