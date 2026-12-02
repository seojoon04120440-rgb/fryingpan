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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

/**
 * F/H: 태양을 품은 백식의 만찬. 즉시 아침이 되고 하늘의 실제 태양이 초거대 코로나 개기일식으로 깨어난다.
 * 머리 위에 칠흑 원반이 떠오르는 동안 사방의 공간이 갈라져 균열이 박히고, 직시 백열 섬광과 함께
 * 균열이 연쇄적으로 터진 뒤 마지막 백식 작열 폭발이 범위 안의 적을 하얀 잿더미로 태워버린다.
 */
public final class EclipseFinale {
	private static final int LINGER = 18;

	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d center;
		int age;
		int rifts;
		Phantoms.Ghost[] ghosts;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private EclipseFinale() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(EclipseFinale::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	private static int blastAt() {
		return EclipseConfig.FINALE_CHARGE + EclipseConfig.FINALE_RIFTS * EclipseConfig.FINALE_CHAIN + 4;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !EclipseSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.ECLIPSE_CLEAVER);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.eclipse_finale_wait", (left + 19) / 20)
					.formatted(Formatting.GRAY), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.ECLIPSE_CLEAVER, EclipseConfig.FINALE_COOLDOWN
				- EclipseConfig.FEAST_CUT * KitchenEnchants.level(stack, KitchenEnchants.WHITE_FEAST));
		EclipseSkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.center = player.getPos();
		CASTS.put(player.getUuid(), cast);
		int total = blastAt() + LINGER;
		EclipseSkills.startEclipse(world, player, total + EclipseConfig.FINALE_ECLIPSE, 260);
		cast.ghosts = EclipseFx.finaleSky(world, cast.center, EclipseConfig.FINALE_RADIUS, EclipseConfig.FINALE_CHARGE, total - EclipseConfig.FINALE_CHARGE);
		EclipseSkills.busy(player, total);
		EclipseSkills.send(player, EclipseAnim.FINALE);
		EclipseSkills.markDirty(player);
		EclipseSkills.refresh(player);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, total, 1, false, true, true));
		player.sendMessage(Text.translatable("message.fryingpan.eclipse_finale").formatted(Formatting.GOLD, Formatting.BOLD), true);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.6F, 0.5F);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BELL_RESONATE, 1.4F, 0.5F);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.8F, 1.4F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			if (owner.isRemoved() || owner.getWorld() != cast.world || !EclipseSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				if (cast.ghosts != null) {
					for (Phantoms.Ghost ghost : cast.ghosts) {
						ghost.kill();
					}
				}
				EclipseSkills.markDirty(owner);
				EclipseSkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		int now = world.getServer().getTicks();
		int charge = EclipseConfig.FINALE_CHARGE;
		// 충전: 사방의 공간이 갈라져 균열이 하나씩 박힌다. 모든 균열은 직시 섬광 뒤 차례로 터진다.
		if (age <= charge && age % Math.max(1, charge / EclipseConfig.FINALE_RIFTS) == 0 && cast.rifts < EclipseConfig.FINALE_RIFTS) {
			int burstAt = now + (charge - age) + 2 + cast.rifts * EclipseConfig.FINALE_CHAIN;
			EclipseSkills.placeRift(world, owner, cast.stack, EclipseFx.randomSpot(cast.center, EclipseConfig.FINALE_RADIUS),
					EclipseFx.randomDir(), EclipseFx.randomRoll(), 3.4F, burstAt, EclipseConfig.FINALE_RIFT_DAMAGE, 3.0);
			cast.rifts++;
			ShearSkills.play(world, cast.center, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9F, 1.3F + 0.04F * cast.rifts);
		}
		if (age < charge && age % 6 == 0) {
			ShearSkills.play(world, cast.center, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.0F, 1.4F);
		}
		if (age == charge) { // 직시 백열 섬광: 범위 안의 모든 적의 시야가 하얗게 타오른다.
			for (LivingEntity target : PurgatorySkills.around(world, owner, cast.center, EclipseConfig.FINALE_RADIUS + 4.0)) {
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 100, 0, false, true, true));
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 100, 0, false, false, true));
				EclipseSkills.scorch(world, owner, cast.stack, target, EclipseConfig.SCORCH_TICKS);
			}
			world.spawnParticles(net.minecraft.particle.ParticleTypes.FLASH, cast.center.x, cast.center.y + 3.0, cast.center.z,
					1, 0.0, 0.0, 0.0, 0.0);
			ShearSkills.play(world, cast.center, SoundEvents.ITEM_TRIDENT_THUNDER.value(), 1.4F, 1.2F);
		}
		if (age == blastAt()) {
			blast(cast);
		}
		return age < blastAt() + LINGER;
	}

	/** 마지막 백식 작열 폭발: 방어구를 무시하고 범위 안의 적을 태운다. */
	private static void blast(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		int level = KitchenEnchants.level(stack, KitchenEnchants.WHITE_FEAST);
		int stacks = EclipseSkills.stacks(owner);
		float damage = EclipseConfig.FINALE_DAMAGE + EclipseConfig.FEAST_BONUS * level + EclipseConfig.FINALE_PER_STACK * stacks;
		for (LivingEntity target : PurgatorySkills.around(world, owner, cast.center, EclipseConfig.FINALE_RADIUS)) {
			Stuns.free(target);
			target.timeUntilRegen = 0;
			if (!EclipseSkills.strike(world, owner, stack, target, 0.0F, damage, 0) || !target.isAlive()) {
				continue;
			}
			EclipseSkills.scorch(world, owner, stack, target, EclipseConfig.SCORCH_TICKS * 2);
			Vec3d away = target.getPos().subtract(cast.center);
			double flat = Math.max(0.1, Math.hypot(away.x, away.z));
			target.setVelocity(away.x / flat * 0.6, 0.55, away.z / flat * 0.6);
			target.velocityModified = true;
		}
		EclipseSkills.spendStacks(owner, stacks);
		EclipseFx.finaleBlast(world, cast.center, EclipseConfig.FINALE_RADIUS);
		HitFeel.shake(owner, 2.0F);
	}
}
