package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.damage.DamageTypes;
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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** 강판 후려치기, 강판 방패(피해 감소, 투사체 튕겨내기, 긁힘 반사), 실드 배시 */
public final class GraterSkills {
	static final RegistryKey<DamageType> GRATE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("grate"));
	static final ParticleEffect CHEESE = new DustParticleEffect(0xFFF2B8, 1.1F);
	static final ParticleEffect POWDER = new DustParticleEffect(0xFFFDF2, 0.8F);

	private static final class State {
		PlayerEntity player;
		int swingReadyAt;
		int hitAt = -1;
		ItemStack swingStack;
		int bashReadyAt;
		int feedbackAt;
		final Map<UUID, Integer> reflected = new HashMap<>();
	}

	/** 밀려난 다음에 기절시킬 대상 */
	private record Daze(LivingEntity target, int at) {
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final List<Daze> DAZES = new ArrayList<>();
	/** 피해 처리 도중에는 반사하지 않고 틱 끝에 실행한다. */
	private static final List<Runnable> PENDING = new ArrayList<>();

	private GraterSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(GraterSkills::tick);
		// 정면에서 몸에 닿은 화살·삼지창은 피해 없이 튕겨 나간다.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity instanceof PlayerEntity player && isGuarding(player)
					&& source.getSource() instanceof PersistentProjectileEntity arrow && arrow.getPierceLevel() <= 0
					&& !source.isIn(DamageTypeTags.BYPASSES_SHIELD) && frontal(player, source)
					&& player.getWorld() instanceof ServerWorld world) {
				feedback(world, player);
				return false;
			}
			return true;
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.clear();
			DAZES.clear();
			PENDING.clear();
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
				&& player.getMainHandStack().isOf(FryingPanMod.CHEESE_GRATER);
	}

	public static boolean isGuarding(PlayerEntity player) {
		return usable(player) && player.isUsingItem() && player.getActiveItem().isOf(FryingPanMod.CHEESE_GRATER);
	}

	/** 좌클릭 간격 (클라이언트와 서버 공통) */
	public static int swingInterval(ItemStack stack) {
		return GraterConfig.SWING_INTERVAL;
	}

	static boolean mayHit(PlayerEntity player, LivingEntity target) {
		return !(target instanceof PlayerEntity other) || player.shouldDamagePlayer(other);
	}

	// ------------------------------------------------------------ 좌클릭

	/** 좌클릭: 방패 자세라면 실드 배시, 아니면 후려치기 */
	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| GraterBlizzard.isActive(player)) {
			return;
		}
		if (isGuarding(player)) {
			bash(world, player);
			return;
		}
		if (player.isUsingItem()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		state.swingReadyAt = now + swingInterval(stack) - 2; // 통신 지연을 조금 봐준다.
		state.hitAt = now + GraterConfig.SWING_HIT_DELAY;
		state.swingStack = stack;
		send(player, GraterAnim.SWING);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 0.7F);
	}

	/** 모서리로 내리찍고 옆으로 긁어낸다. */
	private static void strike(ServerWorld world, PlayerEntity player, ItemStack stack) {
		float scrape = GraterConfig.SCRAPE_DAMAGE
				+ GraterConfig.FINE_SCRAPE * KitchenEnchants.level(stack, KitchenEnchants.FINE_BLADES);
		Vec3d right = Vec3d.fromPolar(0.0F, player.getYaw() + 90.0F);
		int hits = 0;
		for (LivingEntity target : ShearSkills.front(world, player, GraterConfig.SWING_RANGE, GraterConfig.SWING_ANGLE)) {
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, GraterConfig.SWING_DAMAGE)) {
				continue; // 방패에 막히면 긁힘도 막힌다.
			}
			hits++;
			if (target.isAlive()) {
				Strikes.weapon = stack;
				ShearSkills.pierce(world, player, target, GRATE, scrape);
				Strikes.weapon = null;
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, GraterConfig.SWING_SLOW, 0));
				Strikes.knockback(world, player, stack, target, 0.35, right.x, right.z);
			}
			shavings(world, target.getBoundingBox().getCenter(), 14);
		}
		Vec3d front = player.getEyePos().add(0.0, -0.5, 0.0)
				.add(Vec3d.fromPolar(player.getPitch() * 0.5F, player.getYaw()).multiply(1.9));
		for (int i = -6; i <= 6; i++) { // 옆으로 긁어낸 자국
			Vec3d at = front.add(right.multiply(i * 0.22)).add(0.0, -i * 0.04, 0.0);
			world.spawnParticles(CHEESE, at.x, at.y, at.z, 2, 0.04, 0.06, 0.04, 0.0);
		}
		ShearSkills.play(world, front, SoundEvents.BLOCK_GRINDSTONE_USE, 0.6F, 1.5F);
		if (hits > 0) {
			ShearSkills.play(world, front, SoundEvents.BLOCK_ANVIL_LAND, 0.35F, 1.7F);
			HitFeel.shake(player, 0.9F);
		}
	}

	/** 하얀 치즈 가루와 금속 마찰 불꽃 */
	static void shavings(ServerWorld world, Vec3d at, int count) {
		world.spawnParticles(CHEESE, at.x, at.y, at.z, count, 0.3, 0.35, 0.3, 0.0);
		world.spawnParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, count / 2, 0.2, 0.25, 0.2, 0.08);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, count / 2, 0.15, 0.2, 0.15, 0.5);
	}

	// ------------------------------------------------------------ 방패

	/** 우클릭: 강판을 전방에 세운다. */
	static void raise(ServerWorld world, PlayerEntity player) {
		State state = state(player);
		state.hitAt = -1;
		Vec3d front = front(player);
		world.spawnParticles(ParticleTypes.WAX_OFF, front.x, front.y, front.z, 8, 0.3, 0.4, 0.3, 0.1);
		ShearSkills.play(world, front, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1.0F, 0.8F);
	}

	private static Vec3d front(PlayerEntity player) {
		return player.getPos().add(0.0, 1.15, 0.0).add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(0.9));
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

	/** 방어 중에 받는 피해. 정면 피해는 75% 줄고, 근접 공격이면 강판이 긁어 준다. (믹스인에서 부름) */
	public static float modifyDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof PlayerEntity player) || !(player.getWorld() instanceof ServerWorld world)
				|| amount <= 0.0F || !isGuarding(player) || source.isIn(DamageTypeTags.BYPASSES_SHIELD)
				|| source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY) || !frontal(player, source)) {
			return amount;
		}
		feedback(world, player);
		if (source.getSource() instanceof LivingEntity attacker && attacker == source.getAttacker() && melee(source)
				&& attacker.squaredDistanceTo(player) <= 36.0) {
			State state = state(player);
			int now = world.getServer().getTicks();
			if (now >= state.reflected.getOrDefault(attacker.getUuid(), 0)) {
				state.reflected.put(attacker.getUuid(), now + GraterConfig.REFLECT_GAP);
				ItemStack stack = player.getMainHandStack();
				PENDING.add(() -> reflect(world, player, stack, attacker));
			}
		}
		return amount * GraterConfig.GUARD_TAKEN;
	}

	/** 몸이나 무기로 직접 때린 공격 (지속 피해나 폭발은 반사하지 않는다) */
	private static boolean melee(DamageSource source) {
		return source.isOf(DamageTypes.MOB_ATTACK) || source.isOf(DamageTypes.MOB_ATTACK_NO_AGGRO)
				|| source.isOf(DamageTypes.PLAYER_ATTACK) || source.isOf(DamageTypes.STING)
				|| source.isOf(DamageTypes.MACE_SMASH);
	}

	/** 막아 낸 순간의 불꽃과 치즈 가루 */
	private static void feedback(ServerWorld world, PlayerEntity player) {
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.feedbackAt) {
			return;
		}
		state.feedbackAt = now + 4;
		Vec3d at = front(player);
		shavings(world, at, 18);
		ShearSkills.play(world, at, SoundEvents.ITEM_SHIELD_BLOCK, 1.0F, 1.3F);
		ShearSkills.play(world, at, SoundEvents.BLOCK_GRINDSTONE_USE, 0.7F, 1.8F);
		send(player, GraterAnim.BLOCK);
		HitFeel.shake(player, 0.7F);
	}

	/** 공격자가 강판 날에 긁힌다: 방어구 무시 피해 + 출혈 + 짧은 경직 */
	private static void reflect(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity attacker) {
		if (!player.isAlive() || !attacker.isAlive() || attacker.getWorld() != world || !mayHit(player, attacker)) {
			return;
		}
		float damage = GraterConfig.REFLECT_DAMAGE
				+ GraterConfig.SPIKE_REFLECT * KitchenEnchants.level(stack, KitchenEnchants.SPIKED_GUARD);
		Strikes.weapon = stack;
		boolean hit = ShearSkills.pierce(world, player, attacker, GRATE, damage);
		Strikes.weapon = null;
		if (!hit) {
			return;
		}
		if (attacker.isAlive()) {
			CleaverBleed.add(world, player, new CleaverBleed.ItemStackLevel(0), attacker, GraterConfig.REFLECT_BLEED);
			Stuns.stun(world, attacker, GraterConfig.REFLECT_STUN);
		}
		Vec3d at = attacker.getBoundingBox().getCenter();
		world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 10, 0.25, 0.35, 0.25, 0.0);
		shavings(world, at, 10);
	}

	/** 앞에서 날아오는 투사체를 닿기 전에 튕겨 낸다. */
	static void deflectScan(ServerWorld world, PlayerEntity player) {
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
			if (pos.add(velocity.multiply(along)).distanceTo(center) <= GraterConfig.DEFLECT_REACH) {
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
			Vec3d back = projectile.getVelocity().multiply(-GraterConfig.DEFLECT_SPEED).add(
					(world.random.nextDouble() - 0.5) * 0.2, 0.12, (world.random.nextDouble() - 0.5) * 0.2);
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
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 20, 0.15, 0.15, 0.15, 0.6);
		feedback(world, player);
	}

	// ------------------------------------------------------------ 실드 배시

	/** 강판을 앞세워 돌진하며 길에 있는 적을 들이받는다. */
	private static void bash(ServerWorld world, PlayerEntity player) {
		State state = state(player);
		int now = world.getServer().getTicks();
		if (player.hasVehicle()) {
			return;
		}
		if (now < state.bashReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.bash_wait", (state.bashReadyAt - now + 19) / 20)
					.formatted(Formatting.GRAY), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		int charge = KitchenEnchants.level(stack, KitchenEnchants.BULLDOZER);
		state.bashReadyAt = now + GraterConfig.BASH_COOLDOWN - GraterConfig.CHARGE_COOLDOWN * charge;
		double range = GraterConfig.BASH_RANGE + GraterConfig.CHARGE_RANGE * charge;
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d start = player.getPos();
		Box body = player.getBoundingBox();
		Vec3d moved = Vec3d.ZERO;
		Set<LivingEntity> crossed = new LinkedHashSet<>();
		// 반 칸씩 나아가며 벽에 막히면 멈춘다. 한 칸 턱은 올라간다.
		for (double d = 0.5; d <= range + 0.001; d += 0.5) {
			Vec3d next = new Vec3d(forward.x * d, moved.y, forward.z * d);
			if (!world.isSpaceEmpty(player, body.offset(next))) {
				next = next.add(0.0, 1.0, 0.0);
				if (!world.isSpaceEmpty(player, body.offset(next))) {
					break;
				}
			}
			moved = next;
			crossed.addAll(Targets.find(world, player, body.offset(moved).expand(0.8, 0.4, 0.8), false));
		}
		// 도착점 바로 앞의 적까지 들이받는다.
		crossed.addAll(Targets.find(world, player, body.offset(moved.add(forward)).expand(0.5, 0.4, 0.5), false));
		Vec3d end = start.add(moved);
		for (double t = 0.0; t <= 1.0; t += 0.08) {
			Vec3d at = start.lerp(end, t).add(0.0, 0.9, 0.0);
			world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y - 0.6, at.z, 2, 0.2, 0.1, 0.2, 0.01);
			world.spawnParticles(CHEESE, at.x, at.y, at.z, 3, 0.25, 0.4, 0.25, 0.0);
		}
		player.requestTeleport(end.x, end.y, end.z);
		player.onLanding();
		send(player, GraterAnim.BASH);
		ShearSkills.play(world, end, SoundEvents.ITEM_SHIELD_BLOCK, 1.2F, 0.6F);
		ShearSkills.play(world, end, SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.2F, 0.7F);
		int hits = 0;
		for (LivingEntity target : crossed) {
			if (!mayHit(player, target)) {
				continue;
			}
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, player, stack, target, GraterConfig.BASH_DAMAGE)) {
				continue;
			}
			hits++;
			if (target.isAlive()) {
				Strikes.knockback(world, player, stack, target, GraterConfig.BASH_KNOCKBACK, forward.x, forward.z);
				target.addVelocity(0.0, 0.2, 0.0);
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, GraterConfig.BASH_SLOW, 2));
				DAZES.add(new Daze(target, now + GraterConfig.BASH_STUN_DELAY));
			}
			shavings(world, target.getBoundingBox().getCenter(), 16);
		}
		if (hits > 0) {
			ShearSkills.play(world, end, SoundEvents.BLOCK_ANVIL_LAND, 0.8F, 1.0F);
		}
		HitFeel.shake(player, hits > 0 ? 1.8F : 0.8F);
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				continue;
			}
			state.reflected.values().removeIf(until -> now >= until);
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (usable(player) && player.getMainHandStack() == state.swingStack) {
					strike(world, player, state.swingStack);
				}
			}
		}
		if (!PENDING.isEmpty()) {
			List<Runnable> run = new ArrayList<>(PENDING);
			PENDING.clear();
			run.forEach(Runnable::run);
		}
		for (Daze daze : List.copyOf(DAZES)) {
			if (now >= daze.at()) {
				DAZES.remove(daze);
				if (daze.target().isAlive() && daze.target().getWorld() instanceof ServerWorld world) {
					Stuns.stun(world, daze.target(), GraterConfig.BASH_STUN);
				}
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		GraterAnimPayload payload = new GraterAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, GraterAnimPayload.ID)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, GraterAnimPayload.ID)) {
			ServerPlayNetworking.send(self, payload);
		}
	}
}
