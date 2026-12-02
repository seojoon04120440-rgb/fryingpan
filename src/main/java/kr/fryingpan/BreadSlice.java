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
 * F: 퍼펙트 슬라이싱. 자세를 잡고 앞의 적들을 식빵 썰듯 가로·세로·대각선으로 빠르게 연속 썰다가,
 * 마지막 일격으로 쌓인 크러스트를 방어 무시 절단 피해로 터뜨리고 짧게 밀쳐 낸다.
 */
public final class BreadSlice {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		int age;
		int slices;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private BreadSlice() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(BreadSlice::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !BreadSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.BREAD_KNIFE);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.bread_slice_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.BREAD_KNIFE, BreadConfig.SLICE_COOLDOWN
				- BreadConfig.PERFECT_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.PERFECT_SLICE));
		BreadSkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		CASTS.put(player.getUuid(), cast);
		BreadSkills.send(player, BreadAnim.SLICE);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, BreadConfig.FINISH_AT, 2, false, false, false));
		player.sendMessage(Text.translatable("message.fryingpan.bread_slice").formatted(Formatting.GOLD, Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 0.9F, 1.4F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 멈춘다. (재사용 대기는 그대로)
			if (owner.isRemoved() || owner.getWorld() != cast.world || !BreadSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		if (age >= BreadConfig.SLICE_START && age < BreadConfig.FINISH_AT
				&& (age - BreadConfig.SLICE_START) % BreadConfig.SLICE_EVERY == 0
				&& cast.slices < BreadConfig.SLICE_COUNT) {
			slice(cast);
		}
		if (age >= BreadConfig.FINISH_AT) {
			finish(cast);
			return false;
		}
		return true;
	}

	private static void slice(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		int index = cast.slices++;
		boolean hit = false;
		for (LivingEntity target : ShearSkills.front(world, owner, BreadConfig.SLICE_RANGE, BreadConfig.SLICE_ANGLE)) {
			float damage = BreadConfig.SLICE_DAMAGE
					+ BreadConfig.FINE_SERRATION * KitchenEnchants.level(cast.stack, KitchenEnchants.FINE_SERRATION);
			if (!BreadSkills.strike(world, owner, cast.stack, target, damage, index % 3 == 0 ? 1 : 0, index % 2 == 0 ? 1 : 0)) {
				continue;
			}
			hit = true;
			if (target.isAlive()) {
				Vec3d v = target.getVelocity(); // 제자리에 붙들려 썰린다.
				target.setVelocity(v.x * 0.2, Math.max(v.y, 0.05), v.z * 0.2);
				target.velocityModified = true;
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 2, 0.25, 0.3, 0.25, 0.3);
		}
		double side = index % 2 == 0 ? 1.0 : -1.0;
		double dist = BreadConfig.SLICE_RANGE - 1.8;
		switch (index % 4) { // 가로, 세로, 양 대각선
			case 0 -> BreadPhantoms.slash(world, owner, false, dist, side * 2.0, 0.0, 3.2F, 5);
			case 1 -> BreadPhantoms.slash(world, owner, false, dist, 0.0, -1.5, 3.2F, 5);
			case 2 -> BreadPhantoms.slash(world, owner, false, dist, side * 1.6, -1.1, 3.2F, 5);
			default -> BreadPhantoms.slash(world, owner, false, dist, side * 1.6, 1.1, 3.2F, 5);
		}
		if (hit) {
			Vec3d at = owner.getEyePos().add(owner.getRotationVector().multiply(2.5));
			ShearSkills.play(world, at, SoundEvents.BLOCK_CHAIN_HIT, 0.7F, 1.4F + (index % 4) * 0.12F);
			ShearSkills.play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.6F, 1.7F);
			HitFeel.shake(owner, 0.3F);
		}
	}

	private static void finish(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		BreadSkills.send(owner, BreadAnim.FINISH);
		float damage = BreadConfig.FINISH_DAMAGE
				+ BreadConfig.PERFECT_SLICE * KitchenEnchants.level(stack, KitchenEnchants.PERFECT_SLICE);
		Vec3d look = owner.getRotationVector();
		Vec3d dir = new Vec3d(look.x, 0.0, look.z).normalize();
		boolean any = false;
		for (LivingEntity target : ShearSkills.front(world, owner, BreadConfig.FINISH_RANGE, BreadConfig.FINISH_ANGLE)) {
			Stuns.free(target);
			int crust = BreadSkills.takeCrust(target);
			if (!BreadSkills.strike(world, owner, stack, target, damage, 0, 0)) {
				continue;
			}
			any = true;
			if (!target.isAlive()) {
				continue;
			}
			BreadSkills.cut(world, owner, stack, target, BreadConfig.FINISH_CUT + crust * BreadConfig.FINISH_PER_CRUST);
			if (target.isAlive()) {
				target.setVelocity(dir.x * BreadConfig.FINISH_KNOCK, 0.25, dir.z * BreadConfig.FINISH_KNOCK);
				target.velocityModified = true;
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6 + crust * 2, 0.3, 0.4, 0.3, 0.3);
			}
		}
		Vec3d mid = owner.getEyePos().add(look.multiply(BreadConfig.FINISH_RANGE - 1.4)).add(0.0, -0.3, 0.0);
		BreadPhantoms.finish(world, owner, BreadConfig.FINISH_RANGE - 1.6);
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, mid.x, mid.y, mid.z, 3, 0.8, 0.5, 0.8, 0.0);
		ShearSkills.play(world, mid, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.2F, 0.7F);
		ShearSkills.play(world, mid, SoundEvents.BLOCK_ANVIL_LAND, 0.4F, 1.9F);
		HitFeel.shake(owner, any ? 1.0F : 0.5F);
	}
}
