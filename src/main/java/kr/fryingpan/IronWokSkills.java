package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ShulkerBulletEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 축열, 퍼 올리기 강타, 튕겨내기 */
public final class IronWokSkills {
	static final RegistryKey<DamageType> FLAME =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("iron_wok_flame"));
	static final ParticleEffect EMBER = new DustParticleEffect(0xFF6A10, 1.3F);
	static final ParticleEffect RED = new DustParticleEffect(0xE0240C, 1.2F);
	private static final Identifier SEAR = FryingPanMod.id("iron_wok_sear");

	private static final class State {
		PlayerEntity player;
		int heat;
		int coolAt;
		int hurtReadyAt;
		int swingReadyAt;
		int hitAt = -1;
		ItemStack swingStack;
		int parryReadyAt;
		int parryUntil;
		int pushAt = -1;
		boolean parried;
		ItemStack parryStack;
		int feedbackAt;
		int sentHeat = -1;
		int sentMax = -1;
	}

	private record Seared(LivingEntity target, int until) {
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Seared> SEARED = new HashMap<>();

	private IronWokSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(IronWokSkills::tick);
		// 튕겨내는 동안 정면에서 온 공격은 웍이 받아 낸다.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity instanceof PlayerEntity player && player.getWorld() instanceof ServerWorld world
					&& amount > 0.0F && isParrying(player) && !source.isIn(DamageTypeTags.BYPASSES_SHIELD)
					&& !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY) && frontal(player, source)) {
				success(world, player);
				feedback(world, player);
				return false;
			}
			return true;
		});
		// 맞아도 웍이 달아오른다.
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof PlayerEntity player && player.getServer() != null && taken > 0.0F
					&& source.getAttacker() != null && source.getAttacker() != player && usable(player)) {
				State state = state(player);
				int now = player.getServer().getTicks();
				if (now >= state.hurtReadyAt) {
					state.hurtReadyAt = now + IronWokConfig.HURT_GAP;
					heatUp(player, player.getMainHandStack(), 1);
					refresh(player);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			SEARED.values().forEach(seared -> soften(seared.target(), false));
			SEARED.clear();
			STATES.clear();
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

	static boolean usable(PlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && !Stuns.isStunned(player)
				&& player.getMainHandStack().isOf(FryingPanMod.CAST_IRON_WOK);
	}

	// ------------------------------------------------------------ 축열

	public static int heat(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.heat : 0;
	}

	static int maxHeat(ItemStack stack) {
		return IronWokConfig.MAX_HEAT
				+ IronWokConfig.RETENTION_HEAT * KitchenEnchants.level(stack, KitchenEnchants.HEAT_RETENTION);
	}

	static void heatUp(PlayerEntity player, ItemStack stack, int amount) {
		if (player.getServer() == null) {
			return;
		}
		State state = state(player);
		state.heat = MathHelper.clamp(state.heat + amount, 0, maxHeat(stack));
		state.coolAt = player.getServer().getTicks() + IronWokConfig.COOL_DELAY
				+ IronWokConfig.RETENTION_TICKS * KitchenEnchants.level(stack, KitchenEnchants.HEAT_RETENTION);
		sync(state, maxHeat(stack));
	}

	/** 축열을 모두 쓰고 쓴 만큼을 돌려준다. */
	static int spend(PlayerEntity player) {
		State state = state(player);
		int heat = state.heat;
		state.heat = 0;
		sync(state, state.sentMax < 0 ? IronWokConfig.MAX_HEAT : state.sentMax);
		return heat;
	}

	private static void sync(State state, int max) {
		if (state.heat != state.sentHeat || max != state.sentMax) {
			state.sentHeat = state.heat;
			state.sentMax = max;
			toSelf(state.player, new IronWokStatePayload(state.heat, max));
		}
	}

	/** 이 아이템이 지금 보여야 하는 모양 */
	static int lookOf(PlayerEntity player, ItemStack stack) {
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player || player.getMainHandStack() != stack
				|| player.getServer() == null) {
			return IronWokItem.COLD;
		}
		if (IronWokBlast.isActive(player)) {
			return IronWokItem.BLAZE;
		}
		if (player.getServer().getTicks() < state.parryUntil) {
			return IronWokItem.GUARD;
		}
		return state.heat >= IronWokConfig.HOT ? IronWokItem.HOT : IronWokItem.COLD;
	}

	/** 손에 든 웍의 모양을 지금 상태에 맞춘다. */
	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.CAST_IRON_WOK)) {
			IronWokItem.setLook(held, lookOf(player, held));
		}
	}

	/** 달궈진 웍에 맞아 화상을 입고 방어력이 약해진다. */
	static void sear(ServerWorld world, LivingEntity target) {
		target.setOnFireFor(IronWokConfig.SEAR_BURN_SECONDS);
		SEARED.put(target.getUuid(), new Seared(target, world.getServer().getTicks() + IronWokConfig.SEAR_TICKS));
		soften(target, true);
	}

	private static void soften(LivingEntity target, boolean on) {
		EntityAttributeInstance armor = target.getAttributeInstance(EntityAttributes.ARMOR);
		if (armor == null) {
			return;
		}
		armor.removeModifier(SEAR);
		if (on) {
			armor.addTemporaryModifier(new EntityAttributeModifier(SEAR, -IronWokConfig.SEAR_ARMOR,
					EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	/** 웍의 불꽃 피해 (밀치지 않음, 화염 면역에는 안 통한다) */
	static boolean flame(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float amount) {
		Strikes.weapon = stack;
		boolean damaged = ShearSkills.pierce(world, player, target, FLAME, amount);
		Strikes.weapon = null;
		return damaged;
	}

	static void lift(LivingEntity target, double up) {
		if (!MeatHookSkills.boss(target)) {
			Vec3d velocity = target.getVelocity();
			target.setVelocity(velocity.x, Math.max(velocity.y, up), velocity.z);
			target.velocityModified = true;
		}
	}

	// ------------------------------------------------------------ 좌클릭: 퍼 올리기 강타

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| IronWokBlast.isActive(player) || player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.parryUntil || now < state.swingReadyAt) {
			return;
		}
		state.swingReadyAt = now + IronWokConfig.INTERVAL - 1; // 통신 지연을 조금 봐준다.
		state.hitAt = now + IronWokConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		send(player, IronWokAnim.SCOOP);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9F, 0.7F);
	}

	private static void scoop(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		int heat = state.heat;
		float damage = IronWokConfig.DAMAGE + IronWokConfig.HEAT_DAMAGE * heat
				+ IronWokConfig.SEASONED_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.SEASONED_IRON);
		List<LivingEntity> targets = ShearSkills.front(world, player, IronWokConfig.RANGE, IronWokConfig.ANGLE);
		List<LivingEntity> struck = new ArrayList<>();
		for (LivingEntity target : targets) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, damage)) {
				continue;
			}
			struck.add(target);
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.25, 0.3, 0.25, 0.3);
			if (heat > 0) {
				if (target.isAlive()) {
					flame(world, player, stack, target, IronWokConfig.HEAT_FLAME * heat);
				}
				world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 3 * heat, 0.25, 0.3, 0.25, 0.08);
				world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, heat, 0.2, 0.2, 0.2, 0.4);
			}
			if (target.isAlive()) {
				if (heat >= IronWokConfig.HOT) {
					sear(world, target);
				}
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, IronWokConfig.KNOCKBACK, away.x, away.z);
				lift(target, IronWokConfig.LIFT);
			}
		}
		Vec3d front = player.getEyePos().add(0.0, -0.5, 0.0).add(player.getRotationVector().multiply(1.8));
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, front.x, front.y, front.z, 1, 0.1, 0.1, 0.1, 0.0);
		if (struck.isEmpty()) {
			return;
		}
		if (heat > 0) {
			splash(world, player, stack, struck, IronWokConfig.HEAT_SPLASH * heat);
		}
		heatUp(player, stack, 1);
		refresh(player);
		ShearSkills.play(world, front, SoundEvents.BLOCK_ANVIL_PLACE, 0.5F, 1.1F + 0.03F * heat);
		ShearSkills.play(world, front, SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.8F);
		if (heat >= IronWokConfig.HOT) {
			ShearSkills.play(world, front, SoundEvents.ITEM_FIRECHARGE_USE, 0.7F, 1.2F);
		}
		HitFeel.shake(player, 0.8F);
	}

	/** 맞은 적 둘레의 다른 적에게 불꽃이 튄다. (한 번씩) */
	private static void splash(ServerWorld world, PlayerEntity player, ItemStack stack, List<LivingEntity> struck,
			float amount) {
		for (LivingEntity other : Targets.find(world, player,
				player.getBoundingBox().expand(IronWokConfig.RANGE + IronWokConfig.SPLASH_RADIUS + 1.0), true)) {
			if (struck.contains(other) || !ShearSkills.mayHit(player, other) || struck.stream().noneMatch(
					target -> other.distanceTo(target) <= IronWokConfig.SPLASH_RADIUS && target.canSee(other))) {
				continue;
			}
			if (flame(world, player, stack, other, amount)) {
				Vec3d at = other.getBoundingBox().getCenter();
				world.spawnParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 8, 0.25, 0.3, 0.25, 0.04);
			}
		}
	}

	// ------------------------------------------------------------ 우클릭: 튕겨내기

	public static boolean isParrying(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && player.getServer() != null
				&& player.getServer().getTicks() < state.parryUntil
				&& usable(player) && player.getMainHandStack() == state.parryStack;
	}

	static boolean parry(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| IronWokBlast.isActive(player)) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.parryReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.iron_wok_parry_wait",
					(state.parryReadyAt - now + 19) / 20).formatted(Formatting.GRAY), true);
			return false;
		}
		ItemStack stack = player.getMainHandStack();
		state.parryReadyAt = now + IronWokConfig.PARRY_COOLDOWN
				- IronWokConfig.REBOUND_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.IRON_REBOUND);
		state.parryUntil = now + IronWokConfig.PARRY_TICKS;
		state.pushAt = now + IronWokConfig.PUSH_DELAY;
		state.parried = false;
		state.parryStack = stack;
		state.hitAt = -1;
		IronWokItem.setLook(stack, IronWokItem.GUARD);
		send(player, IronWokAnim.GUARD);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1.2F, 0.7F);
		deflectScan(world, player);
		return true;
	}

	/** 다가온 적을 밀쳐낸다. */
	private static void push(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.parryStack;
		float damage = IronWokConfig.PUSH_DAMAGE
				+ IronWokConfig.REBOUND_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.IRON_REBOUND);
		boolean hit = false;
		for (LivingEntity target : ShearSkills.front(world, player, IronWokConfig.PUSH_RANGE,
				IronWokConfig.PUSH_ANGLE)) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, damage)) {
				continue;
			}
			hit = true;
			if (target.isAlive()) {
				if (state.heat >= IronWokConfig.HOT) {
					sear(world, target);
				}
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, IronWokConfig.PUSH_KNOCKBACK, away.x, away.z);
			}
		}
		Vec3d front = front(player);
		world.spawnParticles(ParticleTypes.CLOUD, front.x, front.y, front.z, 12, 0.5, 0.5, 0.5, 0.15);
		ShearSkills.play(world, front, SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.6F);
		if (hit) {
			success(world, player);
			feedback(world, player);
		}
	}

	/** 튕겨내기 성공: 한 번의 자세마다 한 번만 축열과 이점을 준다. */
	private static void success(ServerWorld world, PlayerEntity player) {
		State state = state(player);
		if (state.parried) {
			return;
		}
		state.parried = true;
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, IronWokConfig.PARRY_BUFF, 0));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, IronWokConfig.PARRY_BUFF, 0));
		heatUp(player, state.parryStack, IronWokConfig.PARRY_HEAT);
	}

	private static Vec3d front(PlayerEntity player) {
		return player.getPos().add(0.0, 1.15, 0.0).add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(1.0));
	}

	/** 막아 낸 순간의 불꽃과 쇳소리 */
	private static void feedback(ServerWorld world, PlayerEntity player) {
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.feedbackAt) {
			return;
		}
		state.feedbackAt = now + 3;
		Vec3d at = front(player);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 18, 0.3, 0.35, 0.3, 0.6);
		world.spawnParticles(EMBER, at.x, at.y, at.z, 10, 0.35, 0.4, 0.35, 0.0);
		ShearSkills.play(world, at, SoundEvents.BLOCK_ANVIL_LAND, 0.6F, 1.7F);
		HitFeel.shake(player, 0.6F);
	}

	/** 정면(좌우 90도 안)에서 온 공격인지 */
	private static boolean frontal(PlayerEntity player, DamageSource source) {
		Vec3d from = source.getPosition();
		Entity direct = source.getSource();
		if (direct instanceof ProjectileEntity projectile && projectile.getVelocity().lengthSquared() > 0.01) {
			from = player.getPos().subtract(projectile.getVelocity().normalize().multiply(2.0));
		}
		if (from == null) {
			return false;
		}
		Vec3d to = new Vec3d(from.x - player.getX(), 0.0, from.z - player.getZ());
		return to.dotProduct(Vec3d.fromPolar(0.0F, player.getHeadYaw())) > 0.0;
	}

	/** 앞에서 날아오는 투사체를 닿기 전에 쳐서 되돌린다. */
	private static void deflectScan(ServerWorld world, PlayerEntity player) {
		Vec3d center = player.getBoundingBox().getCenter();
		for (ProjectileEntity projectile : world.getEntitiesByClass(ProjectileEntity.class,
				player.getBoundingBox().expand(6.0), found -> !found.isRemoved() && deflectable(player, found))) {
			Vec3d pos = projectile.getPos();
			Vec3d velocity = projectile.getVelocity();
			Vec3d to = center.subtract(pos);
			Vec3d flat = new Vec3d(pos.x - player.getX(), 0.0, pos.z - player.getZ());
			boolean ahead = flat.length() < 0.3
					|| flat.normalize().dotProduct(Vec3d.fromPolar(0.0F, player.getYaw())) > 0.2;
			if (velocity.lengthSquared() < 0.01 || to.dotProduct(velocity) <= 0.0 || !ahead) {
				continue; // 박혀 있거나, 멀어지거나, 옆·뒤에서 오는 것
			}
			double along = Math.clamp(to.dotProduct(velocity) / velocity.lengthSquared(), 0.0, 1.0);
			if (pos.add(velocity.multiply(along)).distanceTo(center) <= IronWokConfig.DEFLECT_REACH) {
				deflect(world, player, projectile);
			}
		}
	}

	private static boolean deflectable(PlayerEntity player, ProjectileEntity projectile) {
		Entity owner = projectile.getOwner();
		return !(projectile instanceof FishingBobberEntity) && !(projectile instanceof EnderPearlEntity)
				&& owner != player && (owner == null || !player.isTeammate(owner))
				&& !(projectile instanceof TridentEntity trident && trident.isNoClip()); // 돌아가는 중인 삼지창
	}

	private static void deflect(ServerWorld world, PlayerEntity player, ProjectileEntity projectile) {
		Vec3d at = projectile.getBoundingBox().getCenter();
		if (projectile instanceof ShulkerBulletEntity) {
			projectile.discard(); // 표적을 따라오므로 부순다.
		} else {
			Vec3d back = projectile.getVelocity().multiply(-IronWokConfig.DEFLECT_SPEED).add(
					(world.random.nextDouble() - 0.5) * 0.15, 0.1, (world.random.nextDouble() - 0.5) * 0.15);
			// 삼지창은 주인의 아이템이라 주인을 바꾸지 않는다.
			if (!(projectile instanceof TridentEntity)) {
				if (projectile instanceof PersistentProjectileEntity arrow) {
					PersistentProjectileEntity.PickupPermission pickup = arrow.pickupType;
					arrow.setOwner(player);
					arrow.pickupType = pickup;
				} else {
					projectile.setOwner(player);
				}
			}
			projectile.setVelocity(back);
			projectile.velocityModified = true;
		}
		world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 10, 0.15, 0.15, 0.15, 0.1);
		success(world, player);
		feedback(world, player);
	}

	/** 예약된 타격과 튕겨내기를 바로 멈춘다. */
	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.hitAt = -1;
			state.pushAt = -1;
			state.parryUntil = 0;
		}
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (Map.Entry<UUID, Seared> entry : List.copyOf(SEARED.entrySet())) {
			Seared seared = entry.getValue();
			if (now >= seared.until() || seared.target().isRemoved() || !seared.target().isAlive()) {
				soften(seared.target(), false);
				SEARED.remove(entry.getKey(), seared);
			}
		}
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new IronWokStatePayload(0, IronWokConfig.MAX_HEAT));
				continue;
			}
			if (state.heat > 0 && now >= state.coolAt) { // 천천히 식는다.
				state.heat--;
				state.coolAt = now + IronWokConfig.COOL_INTERVAL;
				sync(state, state.sentMax < 0 ? IronWokConfig.MAX_HEAT : state.sentMax);
				refresh(player);
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					scoop(world, state);
				}
			}
			if (state.parryUntil > 0) {
				boolean held = usable(player) && player.getMainHandStack() == state.parryStack;
				if (!held || now >= state.parryUntil) {
					state.parryUntil = 0;
					state.pushAt = -1;
					IronWokItem.setLook(state.parryStack, lookOf(player, state.parryStack));
				} else {
					deflectScan(world, player);
					if (state.pushAt >= 0 && now >= state.pushAt) {
						state.pushAt = -1;
						push(world, state);
					}
				}
			}
			if (player.getMainHandStack().isOf(FryingPanMod.CAST_IRON_WOK) && state.heat >= IronWokConfig.HOT
					&& now % 6 == 0) { // 달궈진 웍에서 불티가 난다.
				Vec3d at = front(player).add(0.0, -0.3, 0.0);
				world.spawnParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 1, 0.3, 0.1, 0.3, 0.01);
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new IronWokAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, payload.getId())) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		toSelf(player, payload);
	}

	private static void toSelf(PlayerEntity player, CustomPayload payload) {
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, payload.getId())) {
			ServerPlayNetworking.send(self, payload);
		}
	}
}
