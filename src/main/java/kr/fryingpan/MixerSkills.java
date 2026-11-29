package kr.fryingpan;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 핸드믹서의 연타, 흡입 소용돌이, 터보 과부하(F) */
public final class MixerSkills {
	public static final Identifier TURBO_ID = FryingPanMod.id("mixer_turbo");
	public static final Identifier BRACE_ID = FryingPanMod.id("mixer_brace");

	private static final class State {
		PlayerEntity player;
		int cooling;           // 터보를 켤 때의 냉각 팬 레벨
		int vortexStart = -1;
		int turboEnd = -1;
		int overheatEnd;
		int turboReadyAt;
		int rightReadyAt;
		int spinUntil;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** 이번 틱 동안만 넉백을 받지 않게 해 둔 대상 */
	private static final Set<LivingEntity> BRACED = new HashSet<>();

	private MixerSkills() {
	}

	static void register() {
		// 믹서의 타격은 무적 시간을 무시하고 전부 들어가며, 밀어내지 않는다.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (source.isOf(DamageTypes.PLAYER_ATTACK) && source.getAttacker() instanceof PlayerEntity attacker
					&& attacker.getMainHandStack().isOf(FryingPanMod.HAND_MIXER)
					&& (Strikes.weapon == null || Strikes.weapon.isOf(FryingPanMod.HAND_MIXER))) {
				entity.timeUntilRegen = 0;
				brace(entity);
			}
			return true;
		});
		ServerTickEvents.END_SERVER_TICK.register(MixerSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			STATES.clear();
			BRACED.clear();
		});
	}

	private static void brace(LivingEntity target) {
		EntityAttributeInstance resistance = target.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
		if (resistance != null && !resistance.hasModifier(BRACE_ID)) {
			resistance.addTemporaryModifier(
					new EntityAttributeModifier(BRACE_ID, 1.0, EntityAttributeModifier.Operation.ADD_VALUE));
			BRACED.add(target);
		}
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

	// ---- 좌클릭 ----

	static void onMeleeHit(ServerWorld world, PlayerEntity player, ItemStack mixer, LivingEntity target) {
		State state = state(player);
		int now = world.getServer().getTicks();
		state.spinUntil = now + MixerConfig.SPIN_LINGER;
		Vec3d at = target.getBoundingBox().getCenter();
		play(world, player, SoundEvents.BLOCK_GRINDSTONE_USE, 0.15F, 1.9F);

		if (state.turboEnd >= 0 && target.isAlive()) {
			// 감전: 방어구를 무시하는 추가 피해와 짧은 경직
			float shock = MixerConfig.SHOCK_DAMAGE
					+ MixerConfig.VOLTAGE_DAMAGE * KitchenEnchants.level(mixer, KitchenEnchants.HIGH_VOLTAGE);
			target.timeUntilRegen = 0;
			target.damage(world, world.getDamageSources().indirectMagic(player, player), shock);
			target.addStatusEffect(new StatusEffectInstance(
					StatusEffects.SLOWNESS, MixerConfig.SHOCK_STUN_TICKS, 3));
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 14, 0.3, 0.4, 0.3, 0.4);
			play(world, player, SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.35F, 1.8F);
		} else {
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 4, 0.2, 0.3, 0.2, 0.2);
		}
	}

	// ---- 우클릭 ----

	static void startVortex(ServerWorld world, PlayerEntity player) {
		state(player).vortexStart = world.getServer().getTicks();
		play(world, player, SoundEvents.ENTITY_BREEZE_INHALE, 1.0F, 1.0F);
	}

	static void vortexTick(ServerWorld world, PlayerEntity player, ItemStack mixer, int elapsed) {
		if (player.getItemCooldownManager().isCoolingDown(mixer)) {
			player.stopUsingItem();
			return;
		}
		int suction = KitchenEnchants.level(mixer, KitchenEnchants.STRONG_SUCTION);
		double range = MixerConfig.VORTEX_RANGE + MixerConfig.SUCTION_RANGE * suction;
		double strength = MixerConfig.VORTEX_PULL + MixerConfig.SUCTION_PULL * suction;
		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVector();
		Vec3d flat = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d anchor = player.getPos().add(flat.multiply(MixerConfig.VORTEX_HOLD));
		Box area = new Box(eye, eye).expand(range + 1.5);

		for (LivingEntity target : Targets.find(world, player, area, true)) {
			if (!inCone(eye, look, range, target.getBoundingBox().getCenter(), target.getWidth() / 2.0)
					|| (target instanceof PlayerEntity other && !player.shouldDamagePlayer(other))) {
				continue;
			}
			// 넉백 저항이 있는 대상은 덜 끌려온다. (타격하면 임시 저항이 붙으므로 먼저 읽는다)
			EntityAttributeInstance resistance = target.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
			double resist = resistance == null || resistance.hasModifier(BRACE_ID) ? 0.0 : resistance.getValue();
			if (elapsed % MixerConfig.VORTEX_INTERVAL == 0) {
				Strikes.hit(world, player, mixer, target, MixerConfig.VORTEX_DAMAGE);
			}
			pull(target, anchor, strength * (1.0 - resist));
		}
		for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, area, ItemEntity::isAlive)) {
			if (inCone(eye, look, range, item.getPos(), 0.25) && player.canSee(item)) {
				pull(item, anchor, strength);
			}
		}
		swirl(world, player, eye, look, range, elapsed);
		if (elapsed % 8 == 4) {
			play(world, player, SoundEvents.ENTITY_BREEZE_IDLE_AIR, 1.2F, 1.4F);
		}
	}

	private static boolean inCone(Vec3d eye, Vec3d look, double range, Vec3d pos, double size) {
		Vec3d to = pos.subtract(eye);
		double along = to.dotProduct(look);
		if (along < 0.0 || along > range + size) {
			return false;
		}
		double spread = 0.8 + along * Math.tan(Math.toRadians(MixerConfig.VORTEX_ANGLE));
		return to.subtract(look.multiply(along)).length() <= spread + size;
	}

	private static void pull(Entity target, Vec3d anchor, double strength) {
		if (strength <= 0.0) {
			return;
		}
		double dx = anchor.x - target.getX();
		double dz = anchor.z - target.getZ();
		double distance = Math.sqrt(dx * dx + dz * dz);
		// 가까워지면 느려져서 앞에 모인다.
		double speed = distance < 0.3 ? 0.0 : Math.min(strength, distance * 0.3) / distance;
		double lift = MathHelper.clamp((anchor.y - target.getY()) * 0.15, -0.35, 0.35)
				+ (target.isOnGround() ? 0.12 : 0.0);
		target.setVelocity(dx * speed, lift, dz * speed);
		target.velocityModified = true;
	}

	/** 앞에서 믹서 쪽으로 빨려 들어오는 회오리 */
	private static void swirl(ServerWorld world, PlayerEntity player, Vec3d eye, Vec3d look, double range, int elapsed) {
		Vec3d side = look.crossProduct(new Vec3d(0.0, 1.0, 0.0));
		side = side.lengthSquared() < 1.0E-4 ? new Vec3d(1.0, 0.0, 0.0) : side.normalize();
		Vec3d up = side.crossProduct(look);
		Vec3d start = eye.add(0.0, -0.3, 0.0);
		for (int i = 0; i < 12; i++) {
			double phase = (i / 12.0 - elapsed * 0.07) % 1.0;
			double distance = 1.5 + (phase < 0.0 ? phase + 1.0 : phase) * (range - 1.5);
			double angle = elapsed * 0.6 + i * 1.6;
			double radius = 0.2 + distance * 0.22;
			Vec3d around = side.multiply(Math.cos(angle)).add(up.multiply(Math.sin(angle)));
			Vec3d turn = up.multiply(Math.cos(angle)).subtract(side.multiply(Math.sin(angle)));
			Vec3d at = start.add(look.multiply(distance)).add(around.multiply(radius));
			Vec3d motion = turn.multiply(0.8).subtract(look).subtract(around.multiply(0.4));
			// 개수 0 으로 보내면 뒤의 세 값이 날아가는 방향이 된다.
			world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 0, motion.x, motion.y, motion.z, 0.18);
		}
		if (elapsed % 6 == 0) {
			Vec3d far = start.add(look.multiply(range * 0.6));
			world.spawnParticles(ParticleTypes.SMALL_GUST, far.x, far.y, far.z, 1, 0.5, 0.3, 0.5, 0.0);
		}
	}

	private static void endVortex(State state, int now) {
		if (state.vortexStart < 0) {
			return;
		}
		int used = Math.min(now - state.vortexStart, MixerConfig.VORTEX_MAX_TICKS);
		state.vortexStart = -1;
		cooldown(state, now,
				Math.max(MixerConfig.VORTEX_MIN_COOLDOWN, used * MixerConfig.VORTEX_COOLDOWN_RATE));
	}

	/** 우클릭 쿨타임. 이미 더 긴 쿨타임이 있으면 줄이지 않는다. */
	private static void cooldown(State state, int now, int ticks) {
		int until = Math.max(state.rightReadyAt, now + ticks);
		state.rightReadyAt = until;
		if (until > now) {
			state.player.getItemCooldownManager()
					.set(new ItemStack(FryingPanMod.HAND_MIXER), until - now);
		}
	}

	// ---- F ----

	static void tryTurbo(PlayerEntity player) {
		ItemStack mixer = player.getMainHandStack();
		if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isSpectator()
				|| !mixer.isOf(FryingPanMod.HAND_MIXER)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (state.turboEnd >= 0) {
			return;
		}
		if (now < state.turboReadyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.turbo_wait",
					(state.turboReadyAt - now + 19) / 20).formatted(Formatting.RED), true);
			return;
		}
		state.turboEnd = now + MixerConfig.TURBO_TICKS;
		state.cooling = KitchenEnchants.level(mixer, KitchenEnchants.COOLING_FAN);
		state.turboReadyAt = now + MixerConfig.TURBO_COOLDOWN - MixerConfig.COOLING_COOLDOWN * state.cooling;
		setTurboSpeed(player, true);
		markSpinning(mixer, true);
		player.sendMessage(Text.translatable("message.fryingpan.turbo").formatted(Formatting.AQUA), true);
		play(world, player, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.0F, 1.8F);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK,
				player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.4, 0.6, 0.4, 0.6);
	}

	private static void endTurbo(ServerWorld world, State state, int now) {
		state.turboEnd = -1;
		state.spinUntil = now;
		setTurboSpeed(state.player, false);
		int overheat = MixerConfig.OVERHEAT_TICKS - MixerConfig.COOLING_OVERHEAT * state.cooling;
		state.overheatEnd = now + overheat;
		state.player.stopUsingItem();
		endVortex(state, now);
		cooldown(state, now, overheat);
		state.player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, overheat, 1));
		state.player.sendMessage(Text.translatable("message.fryingpan.overheat").formatted(Formatting.RED), true);
		play(world, state.player, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.9F, 0.8F);
	}

	private static void setTurboSpeed(PlayerEntity player, boolean on) {
		EntityAttributeInstance speed = player.getAttributeInstance(EntityAttributes.ATTACK_SPEED);
		if (speed == null || speed.hasModifier(TURBO_ID) == on) {
			return;
		}
		if (on) {
			speed.addTemporaryModifier(new EntityAttributeModifier(TURBO_ID,
					MixerConfig.TURBO_ATTACK_SPEED, EntityAttributeModifier.Operation.ADD_VALUE));
		} else {
			speed.removeModifier(TURBO_ID);
		}
	}

	// ---- 매 틱 ----

	private static void tick(MinecraftServer server) {
		for (LivingEntity target : BRACED) {
			EntityAttributeInstance resistance = target.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
			if (resistance != null) {
				resistance.removeModifier(BRACE_ID);
			}
		}
		BRACED.clear();

		int now = server.getTicks();
		STATES.values().removeIf(state -> !update(state, now));
	}

	/** 더 기억할 것이 없으면 false */
	private static boolean update(State state, int now) {
		PlayerEntity player = state.player;
		if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
			setTurboSpeed(player, false);
			return false;
		}
		ItemStack held = player.getMainHandStack();
		boolean holding = held.isOf(FryingPanMod.HAND_MIXER);

		if (state.vortexStart >= 0
				&& !(player.isUsingItem() && player.getActiveItem().isOf(FryingPanMod.HAND_MIXER))) {
			endVortex(state, now);
		}
		if (state.turboEnd >= 0) {
			if (now >= state.turboEnd) {
				endTurbo(world, state, now);
			} else {
				setTurboSpeed(player, holding); // 빨라지는 것은 믹서를 들고 있을 때만
				if (holding && now % 3 == 0) {
					Vec3d at = player.getEyePos().add(player.getRotationVector().multiply(0.9)).add(0.0, -0.4, 0.0);
					world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 3, 0.25, 0.2, 0.25, 0.1);
				}
			}
		}
		if (now < state.overheatEnd && now % 4 == 0) {
			world.spawnParticles(ParticleTypes.LARGE_SMOKE,
					player.getX(), player.getY() + 1.1, player.getZ(), 3, 0.3, 0.2, 0.3, 0.01);
		}
		boolean spinning = state.turboEnd >= 0 || now < state.spinUntil;
		if (holding && isMarkedSpinning(held) != spinning) {
			markSpinning(held, spinning);
		}
		return spinning || state.vortexStart >= 0 || now < state.overheatEnd
				|| now < state.turboReadyAt || now < state.rightReadyAt;
	}

	// ---- 거품기가 도는 모습 (아이템 모델이 이 표시를 보고 바뀐다) ----

	static boolean isSpinning(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && player.getServer() != null
				&& (state.turboEnd >= 0 || player.getServer().getTicks() < state.spinUntil);
	}

	public static boolean isMarkedSpinning(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		return data != null && Boolean.TRUE.equals(data.getFlag(0));
	}

	public static void markSpinning(ItemStack stack, boolean spinning) {
		if (spinning) {
			stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
					new CustomModelDataComponent(List.of(), List.of(true), List.of(), List.of()));
		} else {
			stack.remove(DataComponentTypes.CUSTOM_MODEL_DATA);
		}
	}

	private static void play(ServerWorld world, PlayerEntity player, SoundEvent sound, float volume, float pitch) {
		world.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
