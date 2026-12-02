package kr.fryingpan;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * 멸망의 모래시계. 맞힌 적에게 시간 균열이 쌓여 느려지고, 균열이 깊을수록 시간 계열 피해가 커진다.
 * 정산은 균열과 기록된 피해를 한꺼번에 터뜨리고, 회귀는 몇 초 전의 자리와 체력으로 되돌린다.
 */
public final class HourglassSkills {
	public static final int DECAY = 0;
	public static final int RECKON = 1;
	public static final int REWIND = 2;
	public static final int SUNDER = 3;
	public static final int HASTE = 4;
	public static final int FINISH = 5;
	public static final String[] NAMES = { "decay", "reckon", "rewind", "sunder", "haste", "epoch" };

	static final RegistryKey<DamageType> RUIN_DAMAGE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("ruin"));

	private record Snap(int tick, ServerWorld world, Vec3d pos, float health) {
	}

	private static final class State {
		PlayerEntity player;
		final Deque<Snap> history = new ArrayDeque<>();
		int nextSnap;
		int swingReadyAt;
		int hitAt = -1;
		boolean alt;
		ItemStack swingStack;
		int busyUntil;
		int hasteUntil;
		boolean wasHeld;
		boolean dirty = true;
		int shownCracks;
		int nextAim;
		final int[] ready = new int[5];
	}

	private static final class Crack {
		LivingEntity target;
		ItemStack stack;
		int stacks;
		float recorded;
		int endAt;
		int nextEffect;
	}

	private static final class Field {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d center;
		int endAt;
		int nextHit;
		int pulses;
	}

	private record Delayed(int at, Runnable task) {
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Crack> CRACKS = new HashMap<>();
	private static final List<Field> FIELDS = new ArrayList<>();
	private static final List<Delayed> DELAYED = new ArrayList<>();

	private HourglassSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HourglassSkills::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> clear());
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
				&& player.getMainHandStack().isOf(FryingPanMod.HOURGLASS_RUIN);
	}

	private static int now(PlayerEntity player) {
		return player.getServer() == null ? 0 : player.getServer().getTicks();
	}

	// ------------------------------------------------------------ 시간 균열

	static int maxCracks(ItemStack stack) {
		return HourglassConfig.MAX_CRACK + HourglassConfig.RIFT_PER_LEVEL * KitchenEnchants.level(stack, KitchenEnchants.DEEP_RIFT);
	}

	public static int cracks(LivingEntity target) {
		Crack crack = CRACKS.get(target.getUuid());
		return crack != null && crack.target == target ? crack.stacks : 0;
	}

	static float recorded(LivingEntity target) {
		Crack crack = CRACKS.get(target.getUuid());
		return crack != null && crack.target == target ? crack.recorded : 0.0F;
	}

	static void addCrack(ServerWorld world, ItemStack stack, LivingEntity target, int amount) {
		int now = world.getServer().getTicks();
		Crack crack = CRACKS.get(target.getUuid());
		if (crack == null || crack.target != target) {
			crack = new Crack();
			crack.target = target;
			CRACKS.put(target.getUuid(), crack);
		}
		crack.stack = stack;
		crack.stacks = Math.min(maxCracks(stack), crack.stacks + amount);
		crack.endAt = now + HourglassConfig.CRACK_HOLD;
		crack.nextEffect = now + 10;
		slowdown(target, crack.stacks);
		world.spawnParticles(ParticleTypes.ENCHANT, target.getX(), target.getBodyY(0.6), target.getZ(), 4 + crack.stacks, 0.3, 0.5, 0.3, 0.4);
	}

	static void clearCracks(LivingEntity target) {
		CRACKS.remove(target.getUuid());
	}

	/** 균열이 깊을수록 이동이 점점 느려지고, 5부터는 공격도 약해진다. */
	private static void slowdown(LivingEntity target, int stacks) {
		int amp = stacks >= 8 ? 3 : stacks >= 6 ? 2 : stacks >= 4 ? 1 : stacks >= 2 ? 0 : -1;
		if (amp >= 0) {
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, amp, false, true, false));
		}
		if (stacks >= 5) {
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 40, 0, false, false, false));
		}
	}

	// ------------------------------------------------------------ 피해

	/** base 는 방어구에 깎이는 피해, pierce 는 방어구를 무시하는 시간 피해. 맞았으면 true. crack 이면 균열 +1 */
	static boolean strike(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float base, float pierce,
			boolean crack) {
		float mult = 1.0F + HourglassConfig.CRACK_BOOST * cracks(target);
		float edge = HourglassConfig.EDGE_PER_LEVEL * KitchenEnchants.level(stack, KitchenEnchants.TEMPORAL_EDGE);
		float before = target.getHealth();
		boolean hit = false;
		if (base > 0.0F) {
			target.timeUntilRegen = 0;
			hit = Strikes.hit(world, player, stack, target, base * mult + edge);
			if (!hit) {
				return false; // 방패에 막혔다.
			}
		}
		if (target.isAlive() && pierce > 0.0F) {
			Strikes.weapon = stack;
			hit |= ShearSkills.pierce(world, player, target, RUIN_DAMAGE, pierce * mult + edge * 0.5F);
			Strikes.weapon = null;
		}
		if (hit) {
			float dealt = Math.max(0.0F, before - (target.isAlive() ? target.getHealth() : 0.0F));
			Crack record = CRACKS.get(target.getUuid());
			if (crack && target.isAlive()) {
				addCrack(world, stack, target, 1);
				record = CRACKS.get(target.getUuid());
			}
			if (record != null && record.target == target) {
				record.recorded = Math.min(HourglassConfig.RECORD_CAP, record.recorded + dealt);
			}
		}
		return hit;
	}

	/** 시선 방향으로 가장 가까운 대상 */
	private static List<LivingEntity> sight(ServerWorld world, PlayerEntity player, double range, double angle) {
		Vec3d eye = player.getEyePos();
		return ShearSkills.front(world, player, range, angle).stream()
				.sorted(Comparator.comparingDouble(target -> target.squaredDistanceTo(eye))).toList();
	}

	// ------------------------------------------------------------ 좌클릭: 크로노 스트라이크

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| HourglassFinale.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt || now < state.busyUntil) {
			return;
		}
		int interval = now < state.hasteUntil ? HourglassConfig.HASTE_INTERVAL : HourglassConfig.INTERVAL;
		state.swingReadyAt = now + interval - 1;
		state.hitAt = now + HourglassConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.alt = !state.alt;
		send(player, state.alt ? HourglassAnim.STRIKE_ALT : HourglassAnim.STRIKE);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_THROW, 0.9F, 0.7F);
	}

	private static void chrono(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		Vec3d eye = player.getEyePos();
		Vec3d tip = eye.add(player.getRotationVector().multiply(2.2)).add(0.0, -0.4, 0.0);
		boolean hitAny = false;
		for (LivingEntity target : ShearSkills.front(world, player, HourglassConfig.STRIKE_RANGE, HourglassConfig.STRIKE_ANGLE)) {
			if (strike(world, player, stack, target, HourglassConfig.STRIKE_DAMAGE, HourglassConfig.STRIKE_PIERCE, true) && target.isAlive()) {
				Strikes.knockback(world, player, stack, target, 0.35, target.getX() - player.getX(), target.getZ() - player.getZ());
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 10, 0.3, 0.4, 0.3, 0.15);
				hitAny = true;
			}
		}
		// 모래시계를 기울여 쏟아낸 모래가 초승달 모양으로 휩쓸고 지나간다.
		Vec3d chest = player.getPos().add(0.0, 1.25, 0.0);
		Vec3d facing = Vec3d.fromPolar(0.0F, player.getYaw());
		boolean flip = state.alt;
		// 눈앞에 시계가 나타나 바늘을 휙 돌리면 모래가 쏟아져 나간다.
		Vec3d side = new Vec3d(facing.z, 0.0, -facing.x).multiply(flip ? -1.9 : 1.9); // 화면 가운데를 피해 옆쪽 아래에 띄운다.
		Phantoms.clock(world, chest.add(facing.multiply(2.2)).add(side).add(0.0, -0.45, 0.0), Phantoms.facing(player.getYaw()).rotateZ(flip ? 0.45F : -0.45F),
				2.0F, 7, flip ? -1.0 : 1.0, null);
		LegendFx.crescent(world, chest, facing, HourglassConfig.STRIKE_RANGE - 1.0, flip ? -70.0 : 70.0, flip ? 70.0 : -70.0,
				flip ? 0.8 : -0.8, 14, ParticleTypes.WAX_ON, ParticleTypes.REVERSE_PORTAL);
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 1, 0.0, 0.0, 0.0, 0.0);
		ShearSkills.play(world, tip, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.0F, 0.6F);
		ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9F, 0.6F);
		if (hitAny) {
			HitFeel.shake(player, 0.9F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 템포럴 슬로우

	static boolean slow(ServerWorld world, PlayerEntity player) {
		if (!usable(player) || HourglassFinale.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		ItemStack stack = player.getMainHandStack();
		if (now < state.busyUntil || player.getItemCooldownManager().isCoolingDown(stack)) {
			return false;
		}
		player.getItemCooldownManager().set(stack, HourglassConfig.SLOW_COOLDOWN);
		send(player, HourglassAnim.SLOW);
		Vec3d eye = player.getEyePos();
		Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
		for (LivingEntity target : ShearSkills.front(world, player, HourglassConfig.SLOW_RANGE, HourglassConfig.SLOW_ANGLE)) {
			if (strike(world, player, stack, target, HourglassConfig.SLOW_DAMAGE, HourglassConfig.SLOW_PIERCE, true) && target.isAlive()) {
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, HourglassConfig.SLOW_TICKS, 3, false, true, true));
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, HourglassConfig.SLOW_TICKS, 1, false, true, false));
				Stuns.stun(world, target, HourglassConfig.SLOW_STUN);
			}
		}
		Vec3d front = eye.add(look.multiply(HourglassConfig.SLOW_RANGE * 0.6)).add(0.0, -0.4, 0.0);
		Phantoms.clock(world, front, Phantoms.facing(player.getYaw()), 6.0F, 18, 0.8, null); // 거대한 시계가 나타나 바늘이 느려지다 멈춘다.
		LegendFx.shockwave(world, player.getPos().add(look.multiply(2.0)), HourglassConfig.SLOW_RANGE, 5, 0.2, ParticleTypes.REVERSE_PORTAL, ParticleTypes.END_ROD);
		ShearSkills.play(world, eye, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.0F, 0.5F);
		ShearSkills.play(world, eye, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 1.0F, 0.4F);
		return true;
	}

	// ------------------------------------------------------------ 전용 키 스킬 5개 (전설 무기 공용 키 슬롯)

	static void skill(PlayerEntity player, int index) {
		if (index == FINISH) {
			HourglassFinale.tryStart(player);
			return;
		}
		if (index < 0 || index > HASTE || !(player.getWorld() instanceof ServerWorld world) || !usable(player)
				|| HourglassFinale.isActive(player) || TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.busyUntil) {
			return;
		}
		int left = state.ready[index] - now;
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.hourglass_wait",
					Text.translatable("skill.fryingpan.hourglass_" + NAMES[index]), (left + 19) / 20).formatted(Formatting.GRAY), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		boolean done = switch (index) {
			case DECAY -> decay(world, player, state, stack);
			case RECKON -> reckon(world, player, state, stack);
			case REWIND -> rewind(world, player, state, stack);
			case SUNDER -> sunder(world, player, state, stack);
			default -> haste(world, player, state, stack);
		};
		if (!done) {
			return;
		}
		int cooldown = HourglassConfig.COOLDOWN[index]
				- HourglassConfig.SAND_COOLDOWN_CUT * KitchenEnchants.level(stack, KitchenEnchants.SWIFT_SAND);
		state.ready[index] = now + Math.max(60, cooldown);
		state.dirty = true;
		refresh(player);
	}

	/** 스킬 1: 쇠퇴의 모래장. 앞쪽 땅에 시간 감속 결계를 펼쳐 안의 적을 늦추고 갉아낸다. */
	private static boolean decay(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + 8;
		Field field = new Field();
		field.owner = player;
		field.world = world;
		field.stack = stack;
		field.center = player.getPos().add(Vec3d.fromPolar(0.0F, player.getYaw()).multiply(HourglassConfig.FIELD_DISTANCE));
		field.endAt = now + HourglassConfig.FIELD_TICKS;
		field.nextHit = now + 4;
		FIELDS.add(field);
		Phantoms.clock(world, field.center.add(0.0, 0.08, 0.0), Phantoms.flat(), (float) HourglassConfig.FIELD_RADIUS * 2.2F, HourglassConfig.FIELD_TICKS, -9.0, null);
		LegendFx.shockwave(world, field.center, HourglassConfig.FIELD_RADIUS, 5, 0.15, ParticleTypes.WAX_ON, ParticleTypes.SCULK_SOUL);
		HitFeel.shake(player, 0.8F);
		send(player, HourglassAnim.DECAY);
		ShearSkills.play(world, field.center, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.2F, 0.5F);
		ShearSkills.play(world, field.center, SoundEvents.BLOCK_SAND_BREAK, 1.2F, 0.5F);
		return true;
	}

	private static void fieldTick(Field field, int now) {
		ServerWorld world = field.world;
		Vec3d c = field.center;
		for (int i = 0; i < 2; i++) { // 가라앉는 모래알
			double a = world.random.nextDouble() * Math.PI * 2.0;
			double r = Math.sqrt(world.random.nextDouble()) * HourglassConfig.FIELD_RADIUS;
			world.spawnParticles(ParticleTypes.WAX_ON, c.x + Math.cos(a) * r, c.y + 0.3 + world.random.nextDouble() * 1.4, c.z + Math.sin(a) * r, 0, 0.0, -0.3, 0.0, 0.1);
		}
		if (now < field.nextHit) {
			return;
		}
		field.nextHit = now + HourglassConfig.FIELD_EVERY;
		field.pulses++;
		for (LivingEntity target : PurgatorySkills.around(world, field.owner, c, HourglassConfig.FIELD_RADIUS)) {
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 2, false, true, false));
			strike(world, field.owner, field.stack, target, 0.0F, HourglassConfig.FIELD_DAMAGE, field.pulses % 2 == 0);
		}
	}

	/** 스킬 2: 인과 정산. 쌓인 균열과 기록된 피해를 한꺼번에 응축해 터뜨린다. */
	private static boolean reckon(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		List<LivingEntity> targets = PurgatorySkills.around(world, player, player.getPos(), HourglassConfig.RECKON_RADIUS);
		if (targets.isEmpty()) {
			player.sendMessage(Text.translatable("message.fryingpan.hourglass_nothing").formatted(Formatting.GRAY), true);
			return false;
		}
		state.busyUntil = now(player) + 8;
		send(player, HourglassAnim.RECKON);
		for (LivingEntity target : targets) {
			int cracks = cracks(target);
			float recorded = recorded(target);
			float damage = HourglassConfig.RECKON_BASE + HourglassConfig.RECKON_PER_CRACK * cracks
					+ HourglassConfig.RECKON_RECORD * recorded;
			Stuns.free(target);
			clearCracks(target);
			if (strike(world, player, stack, target, damage * 0.4F, damage * 0.6F, false) && target.isAlive()) {
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, 0.6, away.x, away.z);
				world.spawnParticles(ParticleTypes.EXPLOSION, target.getX(), target.getBodyY(0.5), target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
			}
			world.spawnParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getBodyY(0.5), target.getZ(), 16, 0.4, 0.5, 0.4, 0.3);
		}
		Phantoms.clock(world, player.getPos().add(0.0, 0.1, 0.0), Phantoms.flat(), (float) HourglassConfig.RECKON_RADIUS * 2.0F, 12, 1.0, null); // 바늘이 한 바퀴 돌아 12시에 닿는 순간 정산
		LegendFx.shockwave(world, player.getPos(), HourglassConfig.RECKON_RADIUS, 6, 0.4, ParticleTypes.WAX_ON, ParticleTypes.REVERSE_PORTAL);
		LegendFx.pillar(world, player.getPos(), 5.0, 0.4, ParticleTypes.SCULK_SOUL, ParticleTypes.END_ROD);
		LegendFx.burst(world, player.getPos().add(0.0, 1.0, 0.0), 40, 0.5, ParticleTypes.WAX_ON);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.0F, 1.4F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 1.2F, 0.5F);
		HitFeel.shake(player, 1.3F);
		return true;
	}

	/** 스킬 3: 시간 회귀. 몇 초 전의 자리와 체력으로 되돌리고 나쁜 상태를 씻어 낸다. */
	private static boolean rewind(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		int window = HourglassConfig.REWIND_TICKS
				+ HourglassConfig.SAND_REWIND_PER_LEVEL * KitchenEnchants.level(stack, KitchenEnchants.SWIFT_SAND);
		Snap back = null;
		for (Snap snap : state.history) { // 오래된 것부터
			if (snap.tick() >= now - window && snap.world() == world) {
				back = snap;
				break;
			}
		}
		if (back == null) {
			player.sendMessage(Text.translatable("message.fryingpan.hourglass_no_memory").formatted(Formatting.GRAY), true);
			return false;
		}
		Vec3d from = player.getPos();
		float missing = Math.max(0.0F, back.health() - player.getHealth());
		state.busyUntil = now + 8;
		send(player, HourglassAnim.REWIND);
		for (double t = 0.0; t <= 1.0; t += 0.2) { // 되감기는 시간의 궤적
			Vec3d at = from.lerp(back.pos(), t);
			world.spawnParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1.0, at.z, 2, 0.2, 0.5, 0.2, 0.1);
		}
		Phantoms.clock(world, from.add(0.0, 1.3, 0.0), Phantoms.facing(player.getYaw()), 4.0F, 10, -3.0, null); // 떠나는 자리: 바늘이 거꾸로 감긴다.
		Phantoms.clock(world, back.pos().add(0.0, 1.3, 0.0), Phantoms.facing(player.getYaw()), 4.0F, 14, -3.0, null);
		LegendFx.shockwave(world, from, 3.5, 4, 0.2, ParticleTypes.WAX_ON, ParticleTypes.END_ROD);
		player.requestTeleport(back.pos().x, back.pos().y, back.pos().z);
		LegendFx.pillar(world, back.pos(), 5.0, 0.4, ParticleTypes.END_ROD, ParticleTypes.WAX_ON);
		player.fallDistance = 0.0F;
		player.setVelocity(Vec3d.ZERO);
		player.velocityModified = true;
		player.heal(missing * HourglassConfig.REWIND_RESTORE + HourglassConfig.REWIND_FLAT);
		for (StatusEffectInstance effect : List.copyOf(player.getStatusEffects())) {
			if (effect.getEffectType().value().getCategory() == StatusEffectCategory.HARMFUL) {
				player.removeStatusEffect(effect.getEffectType());
			}
		}
		player.extinguish();
		state.history.clear();
		state.dirty = true;
		world.spawnParticles(ParticleTypes.HEART, back.pos().x, back.pos().y + 1.4, back.pos().z, 4, 0.4, 0.4, 0.4, 0.0);
		ShearSkills.play(world, from, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.2F, 1.6F);
		ShearSkills.play(world, back.pos(), SoundEvents.ITEM_CHORUS_FRUIT_TELEPORT, 1.2F, 0.6F);
		player.sendMessage(Text.translatable("message.fryingpan.hourglass_rewind").formatted(Formatting.GOLD, Formatting.BOLD), true);
		return true;
	}

	/** 스킬 4: 모래 폭풍 단절. 앞에 거대한 시간 단층을 갈라 끌어당기거나 밀쳐 낸다. */
	private static boolean sunder(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + HourglassConfig.SUNDER_DELAY + 4;
		Vec3d from = player.getPos();
		Vec3d dir = Vec3d.fromPolar(0.0F, player.getYaw());
		send(player, HourglassAnim.SUNDER);
		ShearSkills.play(world, from, SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, 1.2F, 0.5F);
		Vec3d mid = from.add(dir.multiply(HourglassConfig.SUNDER_LENGTH * 0.5));
		int delay = HourglassConfig.SUNDER_DELAY;
		Phantoms.spawn(world, FryingPanMod.HOURGLASS_RUIN, Phantoms.C, mid.add(0.0, 14.0, 0.0), new Quaternionf().rotationZ((float) Math.PI), 8.0F, delay + 3, ghost -> {
			double t = Math.min(1.0, ghost.age / (double) delay); // 하늘에서 거대한 시간 바늘이 내리꽂힌다.
			ghost.pos = mid.add(0.0, 3.4 + 10.0 * (1.0 - t * t), 0.0);
			ghost.rot = new Quaternionf().rotationY((float) Math.atan2(-dir.x, dir.z)).rotateZ((float) Math.PI);
		});
		Phantoms.clock(world, mid.add(0.0, 0.1, 0.0), Phantoms.flat(), (float) HourglassConfig.SUNDER_WIDTH * 3.0F + 4.0F, delay + 6, 0.5, null);
		DELAYED.add(new Delayed(now + HourglassConfig.SUNDER_DELAY, () -> {
			if (!player.isAlive() || player.getWorld() != world) {
				return;
			}
			for (LivingEntity target : PurgatorySkills.lane(world, player, from, dir, HourglassConfig.SUNDER_LENGTH, HourglassConfig.SUNDER_WIDTH)) {
				int cracks = cracks(target);
				float damage = HourglassConfig.SUNDER_DAMAGE + HourglassConfig.SUNDER_PER_CRACK * cracks;
				Stuns.free(target);
				if (!strike(world, player, stack, target, damage * 0.5F, damage * 0.5F, false) || !target.isAlive()) {
					continue;
				}
				addCrack(world, stack, target, 2);
				PurgatorySkills.shred(world, target);
				Vec3d toward = player.getPos().subtract(target.getPos());
				double flat = Math.max(Math.hypot(toward.x, toward.z), 0.01);
				double sign = cracks >= 5 ? 1.0 : -0.8; // 균열이 깊으면 끌려오고, 얕으면 밀려난다.
				target.setVelocity(toward.x / flat * sign, 0.3, toward.z / flat * sign);
				target.velocityModified = true;
			}
			for (double d = 1.0; d <= HourglassConfig.SUNDER_LENGTH; d += 1.4) {
				Vec3d at = from.add(dir.multiply(d));
				for (double side = -HourglassConfig.SUNDER_WIDTH; side <= HourglassConfig.SUNDER_WIDTH; side += 3.0) {
					world.spawnParticles(ParticleTypes.WAX_ON, at.x + dir.z * side, at.y + 0.4, at.z - dir.x * side, 1, 0.1, 0.5, 0.1, 0.1);
				}
				world.spawnParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 0.8, at.z, 1, 0.2, 0.6, 0.2, 0.02);
			}
			for (double d = 1.5; d <= HourglassConfig.SUNDER_LENGTH; d += 1.6) { // 단층을 따라 모래 기둥이 차례로 솟는다.
				Vec3d spot = from.add(dir.multiply(d));
				LegendFx.later(world, (int) (d / 1.6), () -> {
					LegendFx.pillar(world, spot, 5.0, 0.45, ParticleTypes.WAX_ON, ParticleTypes.SCULK_SOUL);
					LegendFx.burst(world, spot.add(0.0, 0.5, 0.0), 8, 0.3, ParticleTypes.REVERSE_PORTAL);
					ShearSkills.play(world, spot, SoundEvents.BLOCK_SAND_BREAK, 0.8F, 0.5F);
				});
			}
			LegendFx.slam(world, from.add(dir.multiply(4.0)), 1.0F);
			ShearSkills.play(world, from.add(dir.multiply(5.0)), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.0F, 0.7F);
			ShearSkills.play(world, from.add(dir.multiply(3.0)), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.4F, 0.4F);
			HitFeel.shake(player, 1.4F);
		}));
		return true;
	}

	/** 스킬 5: 모래시계 반전과 가속. 모래가 거꾸로 흘러 내 시간은 빨라지고 주변 적의 시간은 더 늘어진다. */
	private static boolean haste(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + 8;
		state.hasteUntil = now + HourglassConfig.HASTE_TICKS;
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, HourglassConfig.HASTE_TICKS, 1, false, true, true));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, HourglassConfig.HASTE_TICKS, 1, false, true, true));
		for (int i = 0; i < 4; i++) { // 가속 전에 쓴 스킬의 남은 시간을 되감는다.
			int left = state.ready[i] - now;
			if (left > 0) {
				state.ready[i] -= (int) (left * HourglassConfig.HASTE_REFUND);
			}
		}
		for (LivingEntity target : PurgatorySkills.around(world, player, player.getPos(), HourglassConfig.HASTE_RADIUS)) {
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, HourglassConfig.HASTE_SLOW, 2, false, true, true));
			addCrack(world, stack, target, 1);
		}
		state.dirty = true;
		send(player, HourglassAnim.HASTE);
		for (int i = 0; i < 3; i++) { // 몸 둘레를 빠르게 도는 작은 시계 셋
			int slot = i;
			Phantoms.Ghost[] pair = Phantoms.clock(world, player.getPos(), Phantoms.facing(player.getYaw()), 1.5F, HourglassConfig.HASTE_TICKS, 14.0, null);
			Phantoms.Step handStep = pair[1].step;
			pair[0].step = g -> orbitClock(player, g, slot, false);
			pair[1].step = g -> {
				handStep.run(g);
				orbitClock(player, g, slot, true);
			};
		}
		LegendFx.pillar(world, player.getPos(), 5.0, 0.5, ParticleTypes.END_ROD, ParticleTypes.WAX_ON);
		LegendFx.shockwave(world, player.getPos(), HourglassConfig.HASTE_RADIUS, 6, 0.2, ParticleTypes.END_ROD, ParticleTypes.REVERSE_PORTAL);
		LegendFx.pillar(world, player.getPos(), 7.0, 0.5, ParticleTypes.END_ROD, ParticleTypes.WAX_ON);
		HitFeel.shake(player, 1.0F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.2F, 1.5F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1.value(), 0.8F, 1.4F);
		player.sendMessage(Text.translatable("message.fryingpan.hourglass_haste").formatted(Formatting.GOLD, Formatting.BOLD), true);
		return true;
	}

	private static void orbitClock(PlayerEntity player, Phantoms.Ghost g, int slot, boolean hand) {
		double a = g.age * 0.2 + Math.PI * 2.0 * slot / 3.0;
		g.pos = player.getPos().add(Math.cos(a) * 1.4, 1.1 + 0.3 * Math.sin(g.age * 0.1 + slot), Math.sin(a) * 1.4);
		if (!hand) {
			g.rot = new Quaternionf().rotationY((float) (-a + Math.PI / 2.0));
		} else {
			g.rot = new Quaternionf().rotationY((float) (-a + Math.PI / 2.0)).rotateZ(-g.age * 0.6F);
		}
	}

	// ------------------------------------------------------------ 겉모습

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return HourglassItem.PLAIN;
		}
		if (HourglassFinale.isActive(player)) {
			return HourglassItem.RUIN;
		}
		return hasted(player) ? HourglassItem.INVERTED : HourglassItem.PLAIN;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.HOURGLASS_RUIN)) {
			HourglassItem.setLook(held, lookOf(player, held));
		}
	}

	public static boolean hasted(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && now(player) < state.hasteUntil;
	}

	// ------------------------------------------------------------ 시험과 정리

	public static String zones() {
		return CRACKS.size() + " cracks " + FIELDS.size() + " fields " + DELAYED.size() + " delayed";
	}

	static void clear() {
		CRACKS.clear();
		FIELDS.clear();
		DELAYED.clear();
		STATES.values().forEach(state -> {
			state.hitAt = -1;
			state.busyUntil = 0;
			state.hasteUntil = 0;
			state.history.clear();
			state.dirty = true;
			java.util.Arrays.fill(state.ready, 0);
		});
	}

	static void cancel(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state != null && state.player == player) {
			state.hitAt = -1;
		}
	}

	static int cooldownLeft(PlayerEntity player, int index) {
		State state = STATES.get(player.getUuid());
		return state == null || state.player != player ? 0 : Math.max(0, state.ready[index] - now(player));
	}

	static int historyTicks(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player || state.history.isEmpty()) {
			return 0;
		}
		return now(player) - state.history.peekFirst().tick();
	}

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (Delayed delayed : List.copyOf(DELAYED)) {
			if (now >= delayed.at()) {
				DELAYED.remove(delayed);
				delayed.task().run();
			}
		}
		for (Field field : List.copyOf(FIELDS)) {
			if (now >= field.endAt || field.owner.isRemoved() || field.owner.getWorld() != field.world) {
				FIELDS.remove(field);
			} else {
				fieldTick(field, now);
			}
		}
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new HourglassStatePayload(0, 0, 0, List.of(0, 0, 0, 0, 0, 0)));
				continue;
			}
			if (now >= state.nextSnap) { // 되감을 수 있게 짧은 기억을 남긴다.
				state.nextSnap = now + 5;
				state.history.addLast(new Snap(now, world, player.getPos(), player.getHealth()));
				int keep = HourglassConfig.REWIND_TICKS + 40;
				while (!state.history.isEmpty() && now - state.history.peekFirst().tick() > keep) {
					state.history.removeFirst();
				}
			}
			boolean held = usable(player);
			if (held && !state.wasHeld) {
				state.dirty = true;
			}
			state.wasHeld = held;
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (held && player.getMainHandStack() == state.swingStack) {
					chrono(world, state);
				}
			}
			if (state.hasteUntil > 0 && now >= state.hasteUntil) {
				state.hasteUntil = 0;
				state.dirty = true;
				refresh(player);
			}
			if (held && now % 3 == 0) { // 곁에 흐르는 모래: 가속 중에는 위로 솟는다.
				boolean up = now < state.hasteUntil;
				double a = now * 0.15;
				world.spawnParticles(ParticleTypes.WAX_ON, player.getX() + Math.cos(a) * 0.9, player.getY() + (up ? 0.3 : 1.9),
						player.getZ() + Math.sin(a) * 0.9, 0, 0.0, up ? 1.0 : -1.0, 0.0, 0.08);
			}
			if (held && now >= state.nextAim) {
				state.nextAim = now + 6;
				int shown = 0;
				if (!CRACKS.isEmpty()) {
					List<LivingEntity> aimed = sight(world, player, 24.0, 5.0);
					shown = aimed.isEmpty() ? 0 : cracks(aimed.get(0));
				}
				if (shown != state.shownCracks) {
					state.shownCracks = shown;
					state.dirty = true;
				}
			}
			if (state.dirty && held) {
				state.dirty = false;
				List<Integer> cooldowns = new ArrayList<>();
				for (int i = 0; i < 5; i++) {
					cooldowns.add(Math.max(0, state.ready[i] - now));
				}
				cooldowns.add(SkillCooldowns.remaining(player, FryingPanMod.HOURGLASS_RUIN));
				toSelf(player, new HourglassStatePayload(state.shownCracks, Math.max(0, historyTicks(player)),
						Math.max(0, state.hasteUntil - now), cooldowns));
			}
		}
		for (Crack crack : List.copyOf(CRACKS.values())) {
			LivingEntity target = crack.target;
			if (target.isRemoved() || !target.isAlive() || now >= crack.endAt || !(target.getWorld() instanceof ServerWorld world)) {
				CRACKS.remove(target.getUuid(), crack);
				continue;
			}
			if (now >= crack.nextEffect) { // 균열이 있는 동안 느림이 이어진다.
				crack.nextEffect = now + 10;
				slowdown(target, crack.stacks);
				if (crack.stacks >= 6) {
					world.spawnParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getBodyY(0.6), target.getZ(), 2, 0.3, 0.5, 0.3, 0.05);
				}
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new HourglassAnimPayload(player.getId(), anim);
		for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
			if (other != player && ServerPlayNetworking.canSend(other, payload.getId())) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		toSelf(player, payload);
	}

	static void toSelf(PlayerEntity player, CustomPayload payload) {
		if (player instanceof ServerPlayerEntity self && self.networkHandler != null
				&& ServerPlayNetworking.canSend(self, payload.getId())) {
			ServerPlayNetworking.send(self, payload);
		}
	}

	static void markDirty(PlayerEntity player) {
		state(player).dirty = true;
	}

	static void busy(PlayerEntity player, int ticks) {
		State state = state(player);
		state.busyUntil = Math.max(state.busyUntil, now(player) + ticks);
	}
}
