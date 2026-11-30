package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ShulkerBulletEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** 위빙 회피, 불·전기 절연, 가드 중 투사체를 맨손으로 잡아 되던지기 */
public final class GloveGuard {
	private record Caught(NbtCompound data, double speed) {
	}

	private static final class State {
		PlayerEntity player;
		final List<Caught> caught = new ArrayList<>();
		float returnBonus;       // 잡을 때의 되돌려주기 인챈트
		int dodgeUntil = -1;
		Entity dodged;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** 되던진 투사체 → 피해 배율 */
	private static final Map<Entity, Float> REFLECTED = new WeakHashMap<>();

	private GloveGuard() {
	}

	static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof PlayerEntity player && avoid(player, source)));
		ServerTickEvents.END_SERVER_TICK.register(server -> STATES.values().removeIf(state -> {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				return true;
			}
			if (!state.caught.isEmpty() && !isGuarding(player)) {
				release(world, state);
			}
			return state.caught.isEmpty() && state.dodgeUntil < server.getTicks();
		}));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			STATES.clear();
			REFLECTED.clear();
		});
	}

	private static State state(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player) {
			state = new State();
			state.player = player;
			STATES.put(player.getUuid(), state);
		}
		return state;
	}

	private static boolean isWearing(PlayerEntity player) {
		return player.getMainHandStack().isOf(FryingPanMod.RUBBER_GLOVES) && !player.isSpectator()
				&& !TongsSkills.isHeld(player);
	}

	static boolean isGuarding(PlayerEntity player) {
		return isWearing(player) && player.isUsingItem()
				&& player.getActiveItem().isOf(FryingPanMod.RUBBER_GLOVES);
	}

	static void startGuard(ServerWorld world, PlayerEntity player) {
		GloveFx.play(world, player, SoundEvents.ITEM_ARMOR_EQUIP_LEATHER.value(), 1.0F, 1.3F);
	}

	static void guardTick(ServerWorld world, PlayerEntity player) {
		Box area = player.getBoundingBox().expand(8.0);
		Box hands = player.getBoundingBox().expand(0.8);
		for (ProjectileEntity projectile : world.getEntitiesByClass(ProjectileEntity.class, area, Entity::isAlive)) {
			Vec3d velocity = projectile.getVelocity();
			if (projectile.getOwner() == player || velocity.lengthSquared() < 0.01) {
				continue; // 내 것이거나 바닥에 꽂힌 것
			}
			Vec3d from = projectile.getBoundingBox().getCenter();
			// 두 틱 안에 몸에 닿는 것만 잡는다.
			if (hands.contains(from) || hands.raycast(from, from.add(velocity.multiply(2.0))).isPresent()) {
				intercept(world, player, projectile);
			}
		}
	}

	/** 정면에서 날아오는 투사체를 잡거나 쳐낸다. 처리했으면 true */
	private static boolean intercept(ServerWorld world, PlayerEntity player, ProjectileEntity projectile) {
		if (projectile.isRemoved() || projectile instanceof EnderPearlEntity
				|| projectile instanceof FishingBobberEntity || !isAhead(player, projectile.getPos(), projectile.getVelocity())) {
			return false;
		}
		Vec3d at = projectile.getPos();
		if (projectile instanceof TridentEntity) {
			// 삼지창은 주인의 아이템이라 가져가지 않고 쳐내기만 한다.
			projectile.setVelocity(projectile.getVelocity().multiply(-0.25));
			projectile.velocityModified = true;
			GloveFx.play(world, player, SoundEvents.ITEM_SHIELD_BLOCK, 1.0F, 1.4F);
			return true;
		}
		State state = state(player);
		int level = KitchenEnchants.level(player.getMainHandStack(), KitchenEnchants.RETURN_THROW);
		int capacity = GloveConfig.CATCH_MAX + GloveConfig.RETURN_CAPACITY * level;
		// 셜커 탄환은 표적을 따라가므로 잡아서 없애기만 한다.
		if (!(projectile instanceof ShulkerBulletEntity) && state.caught.size() < capacity) {
			NbtCompound data = new NbtCompound();
			if (projectile.saveSelfNbt(data)) {
				state.caught.add(new Caught(data, projectile.getVelocity().length()));
				state.returnBonus = GloveConfig.RETURN_DAMAGE * level;
				player.sendMessage(Text.translatable("message.fryingpan.caught", state.caught.size())
						.formatted(Formatting.LIGHT_PURPLE), true);
			}
		}
		projectile.discard();
		world.spawnParticles(GloveFx.PINK, at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0.0);
		GloveFx.play(world, player, SoundEvents.ENTITY_ITEM_PICKUP, 1.0F, 0.7F);
		GloveFx.play(world, player, SoundEvents.ENTITY_SLIME_ATTACK, 0.8F, 1.8F);
		GloveFx.send(player, GloveAnim.CATCH, true);
		return true;
	}

	private static boolean isAhead(PlayerEntity player, Vec3d pos, Vec3d velocity) {
		Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d toSource = new Vec3d(pos.x - player.getX(), 0.0, pos.z - player.getZ());
		// 너무 가까우면 위치가 애매하므로 날아온 방향으로 판단한다.
		Vec3d from = toSource.lengthSquared() < 1.0 ? new Vec3d(-velocity.x, 0.0, -velocity.z) : toSource;
		return from.dotProduct(look) > 0.0;
	}

	/** 우클릭을 떼는 순간 보는 방향으로 되던진다. */
	private static void release(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		Vec3d look = player.getRotationVector();
		Vec3d side = look.crossProduct(new Vec3d(0.0, 1.0, 0.0));
		side = side.lengthSquared() < 1.0E-4 ? new Vec3d(1.0, 0.0, 0.0) : side.normalize();
		int count = state.caught.size();
		for (int i = 0; i < count; i++) {
			Caught caught = state.caught.get(i);
			Entity entity = EntityType.loadEntityWithPassengers(caught.data(), world, SpawnReason.TRIGGERED, e -> e);
			if (!(entity instanceof ProjectileEntity projectile)) {
				continue;
			}
			double offset = (i - (count - 1) / 2.0) * 0.22;
			Vec3d start = player.getEyePos().add(look.multiply(1.0)).add(side.multiply(offset)).add(0.0, -0.15, 0.0);
			projectile.setUuid(UUID.randomUUID());
			projectile.setOwner(player);
			projectile.refreshPositionAndAngles(start.x, start.y, start.z, projectile.getYaw(), projectile.getPitch());
			projectile.setVelocity(look.x, look.y, look.z,
					(float) (caught.speed() * GloveConfig.THROW_SPEED), 0.0F);
			// 화살은 속도가 곧 피해라서, 2배 속도에 0.75 를 곱해 원래의 1.5배로 맞춘다.
			float factor = GloveConfig.THROW_DAMAGE * (1.0F + state.returnBonus);
			if (projectile instanceof PersistentProjectileEntity) {
				factor /= (float) GloveConfig.THROW_SPEED;
			}
			REFLECTED.put(projectile, factor);
			world.spawnEntity(projectile);
		}
		state.caught.clear();
		GloveFx.play(world, player, SoundEvents.ENTITY_WIND_CHARGE_THROW, 1.0F, 0.8F);
		GloveFx.play(world, player, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 1.4F);
		GloveFx.send(player, GloveAnim.THROW, true);
	}

	// ---- 회피 ----

	/** 이 피해를 아예 받지 않으면 true */
	private static boolean avoid(PlayerEntity player, DamageSource source) {
		if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isCreative()
				|| !isWearing(player) || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		// 감지 전에 몸에 닿은 투사체도 가드 중이면 잡는다.
		if (isGuarding(player) && source.getSource() instanceof ProjectileEntity projectile
				&& projectile.getOwner() != player && intercept(world, player, projectile)) {
			return true;
		}
		if (!isDodgeable(player, source)) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		Entity attacker = source.getAttacker() != null ? source.getAttacker() : source.getSource();
		if (now < state.dodgeUntil && attacker == state.dodged) {
			return true;
		}
		if (player.timeUntilRegen > 10 && !source.isIn(DamageTypeTags.BYPASSES_COOLDOWN)) {
			return false; // 어차피 무적 시간
		}
		if (world.random.nextFloat() >= dodgeChance(player)) {
			return false;
		}
		state.dodgeUntil = now + GloveConfig.DODGE_GRACE;
		state.dodged = attacker;
		weave(world, player);
		return true;
	}

	/** 적의 근접 공격과 원거리 공격 */
	private static boolean isDodgeable(PlayerEntity player, DamageSource source) {
		Entity attacker = source.getAttacker();
		if (attacker == player || source.isOf(DamageTypes.THORNS) || source.isIn(DamageTypeTags.IS_EXPLOSION)) {
			return false;
		}
		return source.isIn(DamageTypeTags.IS_PROJECTILE)
				|| (attacker instanceof LivingEntity && source.getSource() == attacker);
	}

	static float dodgeChance(PlayerEntity player) {
		float base = isGuarding(player) ? GloveConfig.GUARD_DODGE_CHANCE : GloveConfig.DODGE_CHANCE;
		return base + GloveConfig.WEAVING_CHANCE
				* KitchenEnchants.level(player.getMainHandStack(), KitchenEnchants.WEAVING);
	}

	/** 옆으로 짧게 빠지는 위빙 스텝과 흰 잔상 */
	private static void weave(ServerWorld world, PlayerEntity player) {
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d right = new Vec3d(-forward.z, 0.0, forward.x);
		int side = world.random.nextBoolean() ? 1 : -1;
		if (!safeStep(world, player, right.multiply(side))) {
			side = -side;
		}
		for (double y = 0.2; y <= 1.8; y += 0.2) { // 있던 자리에 남는 잔상
			double width = y > 1.4 ? 0.12 : 0.22;
			world.spawnParticles(GloveFx.WHITE, player.getX(), player.getY() + y, player.getZ(),
					5, width, 0.06, width, 0.0);
		}
		world.spawnParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.15, player.getZ(),
				4, 0.2, 0.05, 0.2, 0.02);
		if (safeStep(world, player, right.multiply(side))) { // 낭떠러지 쪽으로는 움직이지 않는다.
			Vec3d velocity = player.getVelocity();
			player.setVelocity(velocity.x + right.x * side * GloveConfig.WEAVE_SPEED, velocity.y,
					velocity.z + right.z * side * GloveConfig.WEAVE_SPEED);
			player.velocityModified = true;
		}
		GloveFx.play(world, player, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9F, 1.9F);
		GloveFx.play(world, player, SoundEvents.ENTITY_BREEZE_SLIDE, 0.8F, 1.6F);
		GloveFx.send(player, side > 0 ? GloveAnim.WEAVE_RIGHT : GloveAnim.WEAVE_LEFT, true);
	}

	private static boolean safeStep(ServerWorld world, PlayerEntity player, Vec3d direction) {
		Vec3d to = player.getPos().add(direction.multiply(1.1));
		BlockPos below = BlockPos.ofFloored(to.x, to.y - 0.6, to.z);
		return !world.getBlockState(below).getCollisionShape(world, below).isEmpty();
	}

	// ---- 피해 배율 (LivingEntity.modifyAppliedDamage 믹스인에서 호출) ----

	public static float modifyDamage(LivingEntity entity, DamageSource source, float amount) {
		if (source.getSource() != null) {
			Float factor = REFLECTED.get(source.getSource());
			if (factor != null) {
				amount *= factor;
			}
		}
		if (!(entity instanceof PlayerEntity player) || !isWearing(player)
				|| source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return amount;
		}
		if (source.isIn(DamageTypeTags.IS_FIRE) || isElectric(source)) {
			amount *= GloveConfig.ELEMENT_TAKEN;
		}
		if (isGuarding(player) && (source.getAttacker() != null || source.getSource() != null)) {
			amount *= GloveConfig.GUARD_TAKEN;
		}
		return amount;
	}

	/** 번개와 핸드믹서의 감전 */
	private static boolean isElectric(DamageSource source) {
		return source.isOf(DamageTypes.LIGHTNING_BOLT)
				|| (source.isOf(DamageTypes.INDIRECT_MAGIC) && source.getAttacker() instanceof PlayerEntity attacker
						&& attacker.getMainHandStack().isOf(FryingPanMod.HAND_MIXER));
	}

	// ---- 테스트용 ----

	static int caughtCount(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state == null || state.player != player ? 0 : state.caught.size();
	}

	static void forgetDodge(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null) {
			state.dodgeUntil = -1;
		}
	}
}
