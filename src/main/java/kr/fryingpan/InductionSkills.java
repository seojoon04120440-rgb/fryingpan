package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** 1구 인덕션: 출력 단계, 자기장 배쉬, EMP 펄스, 광역 EMP 오버드라이브 */
public final class InductionSkills {
	static final RegistryKey<DamageType> EMP = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("emp"));
	private static final ParticleEffect BLUE = new DustParticleEffect(0x35B8FF, 1.3F);

	private static final class State {
		PlayerEntity player;
		int power;
		int powerUntil;
		int ultAt = -1;
		int domeFrom = -1;
		int ultReadyAt;
		Vec3d center;
		boolean backhand;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private InductionSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(InductionSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
	}

	private static State state(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player) {
			state = new State();
			state.player = player;
			state.ultReadyAt = SkillCooldowns.readyAt(player, FryingPanMod.INDUCTION);
			STATES.put(player.getUuid(), state);
		}
		return state;
	}

	public static int power(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.power : 0;
	}

	/** 다른 플레이어에게 타격 모션을 보여 준다. (본인 화면은 이미 재생 중) */
	public static void beforeAttack(PlayerEntity player) {
		if (player.getWorld() instanceof ServerWorld && player.getMainHandStack().isOf(FryingPanMod.INDUCTION)) {
			State state = state(player);
			send(player, state.backhand ? InductionAnim.BACKHAND : InductionAnim.BASH, false);
			state.backhand = !state.backhand;
		}
	}

	private static void send(PlayerEntity player, int anim, boolean includeSelf) {
		InductionAnimPayload payload = new InductionAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, InductionAnimPayload.ID)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (includeSelf && player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, InductionAnimPayload.ID)) {
			ServerPlayNetworking.send(self, payload);
		}
	}

	private static void setPower(ServerWorld world, State state, ItemStack stack, int power) {
		state.power = Math.max(0, Math.min(InductionConfig.MAX_POWER, power));
		state.powerUntil = world.getServer().getTicks() + InductionConfig.POWER_TICKS
				+ InductionConfig.RESIDUAL_TICKS * KitchenEnchants.level(stack, KitchenEnchants.RESIDUAL_FIELD);
		show(stack, state.power);
		if (state.power > 0) {
			state.player.sendMessage(Text.translatable("message.fryingpan.power", state.power,
					"■".repeat(state.power) + "□".repeat(InductionConfig.MAX_POWER - state.power))
					.formatted(state.power == InductionConfig.MAX_POWER ? Formatting.RED : Formatting.AQUA), true);
		}
	}

	/** 화구와 숫자 표시를 출력 단계에 맞춘다. */
	private static void show(ItemStack stack, int power) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		int shown = data == null || data.getFloat(0) == null ? 0 : data.getFloat(0).intValue();
		if (shown == power) {
			return;
		}
		if (power == 0) {
			stack.remove(DataComponentTypes.CUSTOM_MODEL_DATA);
		} else {
			stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
					new CustomModelDataComponent(List.of((float) power), List.of(), List.of(), List.of()));
		}
	}

	/** 손에 든 인덕션만 지금 출력을 보여 주고, 나머지는 꺼진 모습으로 둔다. */
	static void refreshDisplay(PlayerEntity player, ItemStack stack) {
		show(stack, player.getMainHandStack() == stack ? power(player) : 0);
	}

	private static float shockBonus(ItemStack stack) {
		return InductionConfig.OVERCLOCK_DAMAGE * KitchenEnchants.level(stack, KitchenEnchants.OVERCLOCK);
	}

	private static double rangeBonus(ItemStack stack) {
		return InductionConfig.COIL_RANGE * KitchenEnchants.level(stack, KitchenEnchants.WIDE_COIL);
	}

	/** 방어구를 무시하는 감전 피해. 직전 타격의 무적 시간에 막히지 않는다. */
	private static boolean shock(ServerWorld world, PlayerEntity player, LivingEntity target, float amount) {
		DamageSource source = new DamageSource(
				world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(EMP), player);
		target.timeUntilRegen = 0;
		boolean hurt = target.damage(world, source, amount);
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 14, 0.3, 0.4, 0.3, 0.5);
		return hurt;
	}

	private static List<LivingEntity> enemies(ServerWorld world, PlayerEntity player, Vec3d center, double radius,
			boolean sight) {
		Box area = new Box(center, center).expand(radius + 1.0);
		return Targets.find(world, player, area, sight).stream()
				.filter(target -> target.getBoundingBox().getCenter().distanceTo(center) <= radius + target.getWidth() / 2.0)
				.filter(target -> !(target instanceof PlayerEntity other) || player.shouldDamagePlayer(other))
				.toList();
	}

	static void onMeleeHit(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target) {
		State state = state(player);
		setPower(world, state, stack, state.power + 1);
		if (target.isAlive()) {
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, InductionConfig.BASH_STUN_TICKS, 6));
			shock(world, player, target, InductionConfig.BASH_SHOCK
					+ InductionConfig.BASH_SHOCK_PER_LEVEL * state.power + shockBonus(stack));
		}
		Vec3d at = target.getBoundingBox().getCenter();
		play(world, at, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 1.0F, 1.7F);
		play(world, at, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.7F, 2.0F);
		if (state.power < InductionConfig.MAX_POWER) {
			return;
		}
		// 9단: 자동 자기장 폭발
		double radius = InductionConfig.BURST_RADIUS + rangeBonus(stack);
		for (LivingEntity near : enemies(world, player, at, radius, false)) {
			shock(world, player, near, InductionConfig.BURST_DAMAGE + shockBonus(stack));
		}
		ring(world, at, radius * 0.5, 20);
		ring(world, at, radius, 36);
		world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		play(world, at, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 0.7F, 1.6F);
	}

	static void pulse(ServerWorld world, PlayerEntity player, ItemStack stack) {
		if (!player.isAlive() || player.isSpectator() || player.getItemCooldownManager().isCoolingDown(stack)) {
			return;
		}
		State state = state(player);
		if (state.ultAt >= 0) {
			return;
		}
		int charge = KitchenEnchants.level(stack, KitchenEnchants.FAST_CHARGE);
		player.getItemCooldownManager().set(stack,
				InductionConfig.PULSE_COOLDOWN - InductionConfig.CHARGE_PULSE * charge);
		double range = InductionConfig.PULSE_RANGE + InductionConfig.PULSE_RANGE_PER_LEVEL * state.power
				+ rangeBonus(stack);
		float damage = InductionConfig.PULSE_DAMAGE + InductionConfig.PULSE_DAMAGE_PER_LEVEL * state.power
				+ shockBonus(stack);
		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVector();
		boolean hit = false;
		for (LivingEntity target : enemies(world, player, eye, range, true)) {
			if (inCone(eye, look, range, target.getBoundingBox().getCenter(), target.getWidth() / 2.0)
					&& shock(world, player, target, damage)) {
				Stuns.paralyze(world, target, InductionConfig.PULSE_PARALYZE);
				Vec3d push = target.getPos().subtract(player.getPos());
				target.takeKnockback(0.6, -push.x, -push.z);
				target.velocityModified = true;
				hit = true;
			}
		}
		for (ProjectileEntity projectile : projectiles(world, player, new Box(eye, eye).expand(range + 1.0))) {
			if (inCone(eye, look, range, projectile.getPos(), 0.5)) {
				vaporize(world, projectile);
			}
		}
		cook(world, eye, range + 1.0, item -> inCone(eye, look, range, item.getPos(), 0.5));
		// 퍼져 나가는 파동 고리
		Vec3d side = look.crossProduct(new Vec3d(0.0, 1.0, 0.0));
		side = side.lengthSquared() < 1.0E-4 ? new Vec3d(1.0, 0.0, 0.0) : side.normalize();
		Vec3d up = side.crossProduct(look);
		for (double d = 1.2; d <= range; d += 1.2) {
			double r = d * Math.tan(Math.toRadians(InductionConfig.PULSE_ANGLE)) * 0.8;
			Vec3d center = eye.add(0.0, -0.25, 0.0).add(look.multiply(d));
			int count = 10 + (int) (d * 6);
			for (int i = 0; i < count; i++) {
				double angle = Math.PI * 2.0 * i / count;
				Vec3d at = center.add(side.multiply(Math.cos(angle) * r)).add(up.multiply(Math.sin(angle) * r));
				world.spawnParticles(BLUE, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		if (hit) {
			setPower(world, state, stack, state.power + 1);
		}
		send(player, InductionAnim.PULSE, true);
		HitFeel.shake(player, 0.8F);
		play(world, player.getPos(), SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.0F, 1.9F);
		play(world, player.getPos(), SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 0.8F, 1.8F);
	}

	/** 전자기 가열: 범위 안에 떨어진 생닭다리가 바로 익는다. */
	private static void cook(ServerWorld world, Vec3d center, double radius, Predicate<ItemEntity> inRange) {
		for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, new Box(center, center).expand(radius),
				ItemEntity::isAlive)) {
			if (item.getStack().isOf(KitchenFoods.PREPPED_CHICKEN_DRUMSTICK) && inRange.test(item)) {
				TorchFlame.cook(world, item);
			}
		}
	}

	private static boolean inCone(Vec3d eye, Vec3d look, double range, Vec3d pos, double size) {
		Vec3d to = pos.subtract(eye);
		double along = to.dotProduct(look);
		if (along < 0.0 || along > range + size) {
			return false;
		}
		double spread = 0.4 + along * Math.tan(Math.toRadians(InductionConfig.PULSE_ANGLE));
		return to.subtract(look.multiply(along)).length() <= spread + size;
	}

	/** 날아가는 중이고, 내 것도 아군 것도 아닌 투사체 */
	private static List<ProjectileEntity> projectiles(ServerWorld world, PlayerEntity player, Box area) {
		return world.getEntitiesByClass(ProjectileEntity.class, area, projectile -> projectile.isAlive()
				&& projectile.getOwner() != player
				&& !(projectile.getOwner() != null && player.isTeammate(projectile.getOwner()))
				&& projectile.getVelocity().lengthSquared() > 0.01);
	}

	private static void vaporize(ServerWorld world, ProjectileEntity projectile) {
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, projectile.getX(), projectile.getY(), projectile.getZ(),
				12, 0.1, 0.1, 0.1, 0.4);
		world.spawnParticles(ParticleTypes.SMOKE, projectile.getX(), projectile.getY(), projectile.getZ(),
				6, 0.1, 0.1, 0.1, 0.02);
		if (projectile instanceof TridentEntity) { // 삼지창은 없애지 않고 떨어뜨린다.
			projectile.setVelocity(Vec3d.ZERO);
			projectile.velocityModified = true;
		} else {
			projectile.discard();
		}
	}

	static void tryOverdrive(PlayerEntity player) {
		ItemStack stack = player.getMainHandStack();
		if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isSpectator()
				|| !stack.isOf(FryingPanMod.INDUCTION)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (state.ultAt >= 0) {
			return;
		}
		if (now < state.ultReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.overdrive_wait", (state.ultReadyAt - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		state.ultAt = now + InductionConfig.ULT_WINDUP;
		state.ultReadyAt = now + InductionConfig.ULT_COOLDOWN
				- InductionConfig.CHARGE_ULT * KitchenEnchants.level(stack, KitchenEnchants.FAST_CHARGE);
		SkillCooldowns.start(player, FryingPanMod.INDUCTION, state.ultReadyAt - now);
		send(player, InductionAnim.ULT, true);
		play(world, player.getPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, 1.4F, 1.6F);
	}

	private static void overdrive(ServerWorld world, State state, ItemStack stack) {
		PlayerEntity player = state.player;
		Vec3d center = player.getPos().add(0.0, 0.5, 0.0);
		double radius = InductionConfig.ULT_RADIUS + rangeBonus(stack);
		float damage = InductionConfig.ULT_DAMAGE + InductionConfig.ULT_DAMAGE_PER_LEVEL * state.power
				+ shockBonus(stack);
		for (LivingEntity target : enemies(world, player, center, radius, false)) {
			// 버프와 가드를 먼저 벗긴다.
			for (StatusEffectInstance effect : List.copyOf(target.getStatusEffects())) {
				if (effect.getEffectType().value().getCategory() == StatusEffectCategory.BENEFICIAL) {
					target.removeStatusEffect(effect.getEffectType());
				}
			}
			if (target.isUsingItem()) {
				if (target instanceof PlayerEntity other) {
					other.getItemCooldownManager().set(target.getActiveItem(), InductionConfig.ULT_STUN + 40);
				}
				target.stopUsingItem();
			}
			shock(world, player, target, damage);
			Stuns.stun(world, target, InductionConfig.ULT_STUN);
		}
		for (ProjectileEntity projectile : projectiles(world, player, new Box(center, center).expand(radius))) {
			vaporize(world, projectile);
		}
		cook(world, center, radius, item -> item.getPos().distanceTo(center) <= radius);
		setPower(world, state, stack, InductionConfig.MAX_POWER);
		state.domeFrom = world.getServer().getTicks();
		state.center = center;
		HitFeel.shake(player, 2.5F);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z, 90, 0.8, 0.3, 0.8, 1.2);
		play(world, center, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0F, 1.7F);
		play(world, center, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 1.5F, 0.8F);
		play(world, center, SoundEvents.BLOCK_ANVIL_LAND, 0.8F, 0.6F);
	}

	/** 바닥에서 퍼져 나가는 반구형 충격파 */
	private static void dome(ServerWorld world, Vec3d center, double radius) {
		for (int ring = 0; ring <= 4; ring++) {
			double tilt = Math.toRadians(ring * 20.0);
			ring(world, center.add(0.0, Math.sin(tilt) * radius, 0.0), Math.cos(tilt) * radius,
					12 + (int) (Math.cos(tilt) * radius * 7));
		}
		for (int i = 0; i < 16; i++) {
			double angle = Math.PI * i / 8.0;
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, center.x + Math.cos(angle) * radius, center.y,
					center.z + Math.sin(angle) * radius, 3, 0.2, 0.4, 0.2, 0.3);
		}
	}

	private static void ring(ServerWorld world, Vec3d center, double radius, int count) {
		for (int i = 0; i < count; i++) {
			double angle = Math.PI * 2.0 * i / count;
			world.spawnParticles(BLUE, center.x + Math.cos(angle) * radius, center.y,
					center.z + Math.sin(angle) * radius, 1, 0.02, 0.02, 0.02, 0.0);
		}
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		STATES.values().removeIf(state -> {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				return true;
			}
			ItemStack held = player.getMainHandStack();
			boolean holding = held.isOf(FryingPanMod.INDUCTION);
			if (state.power > 0 && now >= state.powerUntil) {
				state.power = 0;
			}
			if (holding) {
				show(held, state.power);
				if (state.power > 0 && now % Math.max(2, 11 - state.power) == 0) {
					Vec3d side = Vec3d.fromPolar(0.0F, player.getYaw() + 90.0F);
					Vec3d at = player.getPos().add(side.multiply(0.5))
							.add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(0.5)).add(0.0, 0.8, 0.0);
					world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 1 + state.power / 3,
							0.2, 0.2, 0.2, 0.05);
				}
			}
			if (state.ultAt >= 0 && now >= state.ultAt) {
				state.ultAt = -1;
				if (holding) {
					overdrive(world, state, held);
				}
			}
			if (state.domeFrom >= 0) {
				int age = now - state.domeFrom;
				if (age > 8) {
					state.domeFrom = -1;
				} else if (age % 2 == 0) {
					dome(world, state.center, InductionConfig.ULT_RADIUS * (age + 2) / 10.0);
				}
			}
			return !holding && state.power == 0 && state.ultAt < 0 && state.domeFrom < 0 && now >= state.ultReadyAt;
		});
	}

	private static void play(ServerWorld world, Vec3d at, net.minecraft.sound.SoundEvent sound, float volume, float pitch) {
		world.playSound(null, at.x, at.y, at.z, sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
