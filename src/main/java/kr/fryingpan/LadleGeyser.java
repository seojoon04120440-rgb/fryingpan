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
 * F: 사골 간헐천. 국자를 땅에 꽂으면 조준한 자리 밑에서 끓던 사골 국물이 기둥으로 솟구쳐
 * 적을 공중으로 띄우고, 그 자리에 끓는 웅덩이를 남긴다. 담아 둔 국물이 많을수록 세다.
 */
public final class LadleGeyser {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d center;
		int broth;
		int age;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private LadleGeyser() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(LadleGeyser::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !LadleSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.BONE_LADLE);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.ladle_geyser_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.BONE_LADLE, LadleConfig.GEYSER_COOLDOWN
				- LadleConfig.GEYSER_COOLDOWN_CUT * KitchenEnchants.level(stack, KitchenEnchants.BOILING_GEYSER));
		LadleSkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.center = LadleSkills.aimPoint(world, player, LadleConfig.GEYSER_RANGE);
		cast.broth = LadleSkills.broth(player);
		CASTS.put(player.getUuid(), cast);
		LadleSkills.spendAll(player, stack);
		LadleSkills.refresh(player);
		LadleSkills.send(player, LadleAnim.GEYSER);
		player.sendMessage(Text.translatable("message.fryingpan.ladle_geyser").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BREWING_STAND_BREW, 1.2F, 0.6F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 솟기 전에 멈춘다. (재사용 대기는 그대로)
			if (owner.isRemoved() || owner.getWorld() != cast.world || !LadleSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				LadleSkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		Vec3d c = cast.center;
		if (age < LadleConfig.GEYSER_DELAY) { // 땅이 끓어오르며 흔들린다.
			world.spawnParticles(ParticleTypes.BUBBLE_POP, c.x, c.y + 0.1, c.z, 6, LadleConfig.GEYSER_RADIUS * 0.4, 0.05,
					LadleConfig.GEYSER_RADIUS * 0.4, 0.0);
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
		float damage = LadleConfig.GEYSER_DAMAGE + LadleConfig.GEYSER_STEP * cast.broth
				+ LadleConfig.GEYSER_BONUS * KitchenEnchants.level(stack, KitchenEnchants.BOILING_GEYSER);
		for (LivingEntity target : LadleSkills.around(world, owner, c, LadleConfig.GEYSER_RADIUS)) {
			Stuns.free(target); // 띄워 올려야 하니 묶인 것을 푼다.
			if (!LadleSkills.scaldDamage(world, owner, stack, target, damage) || !target.isAlive()) {
				continue;
			}
			Vec3d v = target.getVelocity();
			target.setVelocity(v.x, Math.max(v.y, LadleConfig.GEYSER_LIFT), v.z);
			target.velocityModified = true;
			LadleSkills.addScald(world, owner, stack, target, 2);
			Stuns.stunOnLanding(world, target, 1, LadleConfig.GEYSER_STUN);
		}
		LadleSkills.addPool(world, owner, stack, c, LadleConfig.GEYSER_RADIUS, LadleConfig.GEYSER_POOL_TICKS);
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
