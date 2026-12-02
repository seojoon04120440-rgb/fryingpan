package kr.fryingpan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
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

/**
 * 만찬의 수확자. 낫으로 적을 베면 수확 스택(영혼의 이삭)이 쌓이고, 스택이 높을수록 참격이 넓고 날카로워진다.
 * 입힌 피해의 일부는 체력으로 돌아오고, 표식과 출혈은 적을 서서히 거두어 간다.
 */
public final class HarvestSkills {
	public static final int MARK = 0;
	public static final int BLITZ = 1;
	public static final int NOVA = 2;
	public static final int FETTER = 3;
	public static final int INVERSION = 4;
	public static final int FINISH = 5;
	public static final String[] NAMES = { "mark", "blitz", "nova", "fetter", "inversion", "finale" };

	static final RegistryKey<DamageType> HARVEST_DAMAGE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("harvest"));

	private static final class State {
		PlayerEntity player;
		int stacks;
		int stackEnd;
		int nextDecay;
		int swingReadyAt;
		int hitAt = -1;
		boolean alt;
		ItemStack swingStack;
		int busyUntil;
		int inversionUntil;
		boolean wasHeld;
		boolean dirty = true;
		final int[] ready = new int[5];
	}

	/** 표식과 출혈: 적 하나에 걸린 수확자의 저주 */
	private static final class Curse {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int markUntil;
		int bleedUntil;
		int nextBleed;
	}

	private static final class Blitz {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d dir;
		Vec3d last;
		int age;
		final Set<UUID> hit = new HashSet<>();
	}

	private record Delayed(int at, Runnable task) {
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Curse> CURSES = new HashMap<>();
	private static final Map<UUID, Blitz> BLITZES = new HashMap<>();
	private static final List<Delayed> DELAYED = new ArrayList<>();

	private HarvestSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HarvestSkills::tick);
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
				&& player.getMainHandStack().isOf(FryingPanMod.BANQUET_HARVESTER);
	}

	private static int now(PlayerEntity player) {
		return player.getServer() == null ? 0 : player.getServer().getTicks();
	}

	// ------------------------------------------------------------ 수확 스택

	static int maxStacks(ItemStack stack) {
		return HarvestConfig.MAX_STACK + HarvestConfig.GRANARY_STACK * KitchenEnchants.level(stack, KitchenEnchants.SOUL_GRANARY);
	}

	public static int stacks(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player ? state.stacks : 0;
	}

	static void addStacks(PlayerEntity player, ItemStack stack, int amount) {
		if (amount <= 0) {
			return;
		}
		State state = state(player);
		state.stacks = Math.min(maxStacks(stack), state.stacks + amount);
		state.stackEnd = now(player) + HarvestConfig.STACK_HOLD
				+ HarvestConfig.GRANARY_HOLD * KitchenEnchants.level(stack, KitchenEnchants.SOUL_GRANARY);
		state.nextDecay = state.stackEnd;
		state.dirty = true;
		refresh(player);
		if (player.getWorld() instanceof ServerWorld world) {
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1.0, player.getZ(), 2 + amount, 0.4, 0.5, 0.4, 0.03);
		}
	}

	static void spendStacks(PlayerEntity player, int amount) {
		State state = state(player);
		state.stacks = Math.max(0, state.stacks - amount);
		state.dirty = true;
		refresh(player);
	}

	public static boolean inverting(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && now(player) < state.inversionUntil;
	}

	/** 입힌 피해에서 흡수하는 비율 */
	private static float leechRate(PlayerEntity player, ItemStack stack) {
		float rate = HarvestConfig.LEECH + HarvestConfig.LEECH_PER_STACK * stacks(player)
				+ HarvestConfig.RAVENOUS_LEECH * KitchenEnchants.level(stack, KitchenEnchants.FAMISHED_SCYTHE);
		return inverting(player) ? rate * HarvestConfig.INVERSION_LEECH : rate;
	}

	private static void leech(ServerWorld world, PlayerEntity player, ItemStack stack, float dealt) {
		float heal = Math.min(HarvestConfig.LEECH_CAP, dealt * leechRate(player, stack));
		if (heal > 0.05F && player.getHealth() < player.getMaxHealth()) {
			player.heal(heal);
			world.spawnParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.2, player.getZ(), 2, 0.3, 0.4, 0.3, 0.02);
		}
	}

	// ------------------------------------------------------------ 표식과 출혈

	public static boolean marked(LivingEntity target) {
		Curse curse = CURSES.get(target.getUuid());
		return curse != null && curse.target == target && curse.markUntil > now(curse.owner);
	}

	public static boolean bleeding(LivingEntity target) {
		Curse curse = CURSES.get(target.getUuid());
		return curse != null && curse.target == target && curse.bleedUntil > now(curse.owner);
	}

	private static Curse curse(PlayerEntity owner, ItemStack stack, LivingEntity target) {
		Curse curse = CURSES.get(target.getUuid());
		if (curse == null || curse.target != target) {
			curse = new Curse();
			curse.target = target;
			CURSES.put(target.getUuid(), curse);
		}
		curse.owner = owner;
		curse.stack = stack;
		return curse;
	}

	static void bleed(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target) {
		Curse curse = curse(owner, stack, target);
		int now = world.getServer().getTicks();
		if (curse.bleedUntil <= now) {
			curse.nextBleed = now + HarvestConfig.BLEED_EVERY;
		}
		curse.bleedUntil = Math.max(curse.bleedUntil, now + HarvestConfig.BLEED_TICKS);
	}

	static void applyMark(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target) {
		Curse curse = curse(owner, stack, target);
		int now = world.getServer().getTicks();
		boolean fresh = curse.markUntil <= now;
		curse.markUntil = now + HarvestConfig.MARK_TICKS;
		if (curse.bleedUntil <= now) {
			curse.nextBleed = now + HarvestConfig.BLEED_EVERY;
		}
		curse.bleedUntil = Math.max(curse.bleedUntil, now + HarvestConfig.MARK_TICKS);
		if (fresh) {
			HarvestPhantoms.mark(world, target, HarvestConfig.MARK_TICKS);
		}
		world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getBodyY(0.7), target.getZ(), 8, 0.3, 0.5, 0.3, 0.05);
	}

	/** 남은 출혈을 한꺼번에 거두어 그 횟수를 돌려준다. */
	static int takeBleed(LivingEntity target) {
		Curse curse = CURSES.get(target.getUuid());
		if (curse == null || curse.target != target) {
			return 0;
		}
		int now = now(curse.owner);
		int left = Math.max(0, (curse.bleedUntil - now) / HarvestConfig.BLEED_EVERY);
		curse.bleedUntil = 0;
		return left;
	}

	// ------------------------------------------------------------ 피해

	/**
	 * base 는 방어구에 깎이는 피해, pierce 는 방어구를 무시하는 수확 피해. 맞았으면 true.
	 * gain 만큼 스택이 쌓이고(표식이 있으면 두 배), 처치하면 1 더 쌓이며, 입힌 피해의 일부는 체력으로 돌아온다.
	 */
	static boolean strike(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float base, float pierce,
			int gain) {
		boolean marked = marked(target);
		float mult = (1.0F + HarvestConfig.STACK_POWER * stacks(player)) * (marked ? 1.0F + HarvestConfig.MARK_BOOST : 1.0F);
		float edge = HarvestConfig.EDGE_PER_LEVEL * KitchenEnchants.level(stack, KitchenEnchants.REAPING_EDGE);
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
			hit |= ShearSkills.pierce(world, player, target, HARVEST_DAMAGE, pierce * mult + edge * 0.5F);
			Strikes.weapon = null;
		}
		if (hit) {
			float dealt = Math.max(0.0F, before - (target.isAlive() ? target.getHealth() : 0.0F));
			leech(world, player, stack, dealt);
			addStacks(player, stack, gain * (marked ? 2 : 1) + (target.isAlive() ? 0 : 1));
		}
		return hit;
	}

	/** 시선 방향으로 가장 가까운 대상 */
	private static List<LivingEntity> sight(ServerWorld world, PlayerEntity player, double range, double angle) {
		Vec3d eye = player.getEyePos();
		return ShearSkills.front(world, player, range, angle).stream()
				.sorted(Comparator.comparingDouble(target -> target.squaredDistanceTo(eye))).toList();
	}

	// ------------------------------------------------------------ 좌클릭: 수확의 대참격

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| HarvestFinale.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt || now < state.busyUntil) {
			return;
		}
		int interval = inverting(player) ? HarvestConfig.INVERSION_INTERVAL : HarvestConfig.INTERVAL;
		state.swingReadyAt = now + interval - 1;
		state.hitAt = now + HarvestConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.alt = !state.alt;
		send(player, state.alt ? HarvestAnim.SWEEP_ALT : HarvestAnim.SWEEP);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_THROW, 0.9F, 0.6F);
	}

	private static void reap(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		int stacks = state.stacks;
		double range = HarvestConfig.SWEEP_RANGE + HarvestConfig.RANGE_PER_STACK * stacks;
		Vec3d eye = player.getEyePos();
		Vec3d tip = eye.add(player.getRotationVector().multiply(2.4)).add(0.0, -0.5, 0.0);
		boolean hitAny = false;
		for (LivingEntity target : ShearSkills.front(world, player, range, HarvestConfig.SWEEP_ANGLE)) {
			if (strike(world, player, stack, target, HarvestConfig.SWEEP_DAMAGE, HarvestConfig.SWEEP_PIERCE, 1) && target.isAlive()) {
				bleed(world, player, stack, target);
				Strikes.knockback(world, player, stack, target, 0.35, target.getX() - player.getX(), target.getZ() - player.getZ());
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 6, 0.3, 0.4, 0.3, 0.0);
				world.spawnParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 2, 0.3, 0.4, 0.3, 0.04);
				hitAny = true;
			} else if (!target.isAlive()) {
				hitAny = true;
			}
		}
		HarvestPhantoms.sweep(world, player, state.alt, stacks);
		if (inverting(player)) { // 풍요의 역전: 참격마다 낫 검기가 앞으로 쏘아진다.
			HarvestPhantoms.wave(world, player, HarvestConfig.WAVE_LENGTH, state.alt);
			Vec3d dir = HarvestPhantoms.forward(player);
			for (LivingEntity target : PurgatorySkills.lane(world, player, player.getPos(), dir, HarvestConfig.WAVE_LENGTH, HarvestConfig.WAVE_WIDTH)) {
				strike(world, player, stack, target, 0.0F, HarvestConfig.WAVE_DAMAGE, 0);
			}
		}
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 1, 0.0, 0.0, 0.0, 0.0);
		ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 0.5F);
		ShearSkills.play(world, tip, SoundEvents.ITEM_TRIDENT_HIT, 0.6F, 0.6F);
		if (hitAny) {
			HitFeel.shake(player, 0.9F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 영혼 낫질 회수

	static boolean spin(ServerWorld world, PlayerEntity player) {
		if (!usable(player) || HarvestFinale.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		ItemStack stack = player.getMainHandStack();
		if (now < state.busyUntil || player.getItemCooldownManager().isCoolingDown(stack)) {
			return false;
		}
		player.getItemCooldownManager().set(stack, HarvestConfig.SPIN_COOLDOWN);
		state.hitAt = -1;
		state.busyUntil = now + 8;
		send(player, HarvestAnim.SPIN);
		HarvestPhantoms.spin(world, player, state.stacks);
		for (int i = 0; i < HarvestConfig.SPIN_PULSES.length; i++) {
			int index = i;
			DELAYED.add(new Delayed(now + HarvestConfig.SPIN_PULSES[i], () -> pull(world, player, stack, index == 0)));
		}
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 1.0F, 0.6F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 0.9F, 0.5F);
		return true;
	}

	private static void pull(ServerWorld world, PlayerEntity player, ItemStack stack, boolean first) {
		if (!player.isAlive() || player.getWorld() != world || player.getMainHandStack() != stack) {
			return;
		}
		Vec3d dest = player.getPos().add(HarvestPhantoms.forward(player).multiply(1.9));
		int hits = 0;
		for (LivingEntity target : ShearSkills.front(world, player, HarvestConfig.SPIN_RANGE, 100.0)) {
			if (!strike(world, player, stack, target, HarvestConfig.SPIN_DAMAGE, HarvestConfig.SPIN_PIERCE, first ? 1 : 0)) {
				continue;
			}
			hits++;
			if (target.isAlive()) {
				Vec3d toward = dest.subtract(target.getPos());
				double flat = Math.max(Math.hypot(toward.x, toward.z), 0.01);
				double speed = Math.min(HarvestConfig.SPIN_PULL, flat * 0.55 + 0.1);
				target.setVelocity(toward.x / flat * speed, 0.22, toward.z / flat * speed);
				target.velocityModified = true;
				world.spawnParticles(CleaverFx.RED, target.getX(), target.getBodyY(0.5), target.getZ(), 5, 0.3, 0.4, 0.3, 0.0);
			}
		}
		if (hits > 0) {
			player.heal(Math.min(HarvestConfig.LEECH_CAP, HarvestConfig.SPIN_HEAL * hits));
			HitFeel.shake(player, 0.8F);
		}
		Vec3d at = player.getEyePos().add(player.getRotationVector().multiply(2.0));
		ShearSkills.play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 0.4F);
		ShearSkills.play(world, at, SoundEvents.BLOCK_CHAIN_HIT, 0.7F, 0.5F);
	}

	// ------------------------------------------------------------ 전용 키 스킬 5개 (전설 무기 공용 키 슬롯)

	static void skill(PlayerEntity player, int index) {
		if (index == FINISH) {
			HarvestFinale.tryStart(player);
			return;
		}
		if (index < 0 || index > INVERSION || !(player.getWorld() instanceof ServerWorld world) || !usable(player)
				|| HarvestFinale.isActive(player) || TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.busyUntil) {
			return;
		}
		int left = state.ready[index] - now;
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.harvest_wait",
					Text.translatable("skill.fryingpan.harvest_" + NAMES[index]), (left + 19) / 20).formatted(Formatting.GRAY), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		boolean done = switch (index) {
			case MARK -> mark(world, player, state, stack);
			case BLITZ -> blitz(world, player, state, stack);
			case NOVA -> nova(world, player, state, stack);
			case FETTER -> fetter(world, player, state, stack);
			default -> inversion(world, player, state, stack);
		};
		if (!done) {
			return;
		}
		state.ready[index] = now + HarvestConfig.COOLDOWN[index];
		state.dirty = true;
		refresh(player);
	}

	/** 스킬 1: 수확의 표식. 시선 끝의 대상과 둘레의 적에게 붉은 추수 표식을 새긴다. */
	private static boolean mark(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		List<LivingEntity> sight = sight(world, player, HarvestConfig.MARK_RANGE, HarvestConfig.MARK_AIM);
		if (sight.isEmpty()) {
			player.sendMessage(Text.translatable("message.fryingpan.harvest_no_mark").formatted(Formatting.GRAY), true);
			return false;
		}
		LivingEntity main = sight.get(0);
		Set<LivingEntity> marked = new LinkedHashSet<>();
		marked.add(main);
		marked.addAll(PurgatorySkills.around(world, player, main.getPos(), HarvestConfig.MARK_SPLASH));
		for (LivingEntity target : marked) {
			applyMark(world, player, stack, target);
		}
		state.busyUntil = now(player) + 6;
		send(player, HarvestAnim.MARK);
		Vec3d at = main.getPos();
		LegendFx.shockwave(world, at, HarvestConfig.MARK_SPLASH, 4, 0.15, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SCULK_SOUL);
		LegendFx.pillar(world, at, 4.0, 0.3, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SOUL);
		ShearSkills.play(world, at, SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, 1.0F, 0.6F);
		ShearSkills.play(world, at, SoundEvents.BLOCK_BELL_USE, 0.8F, 0.5F);
		HitFeel.shake(player, 0.6F);
		return true;
	}

	/** 스킬 2: 사신의 돌진 베기. 검은 안개와 함께 앞으로 돌진하며 길 위의 모든 적을 벤다. */
	private static boolean blitz(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		Blitz dash = new Blitz();
		dash.owner = player;
		dash.world = world;
		dash.stack = stack;
		dash.dir = HarvestPhantoms.forward(player);
		dash.last = player.getPos();
		BLITZES.put(player.getUuid(), dash);
		state.busyUntil = now(player) + HarvestConfig.BLITZ_TICKS + 5;
		send(player, HarvestAnim.BLITZ);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 1.2F, 0.7F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.0F, 0.6F);
		return true;
	}

	private static boolean blitzTick(Blitz dash) {
		PlayerEntity owner = dash.owner;
		ServerWorld world = dash.world;
		if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != world) {
			return false;
		}
		int age = ++dash.age;
		Vec3d v = owner.getVelocity();
		owner.setVelocity(dash.dir.x * HarvestConfig.BLITZ_SPEED, Math.max(v.y, 0.0), dash.dir.z * HarvestConfig.BLITZ_SPEED);
		owner.velocityModified = true;
		Vec3d now = owner.getPos();
		Vec3d span = now.subtract(dash.last);
		double length = Math.max(2.2, span.length() + 1.6);
		for (LivingEntity target : PurgatorySkills.lane(world, owner, dash.last.subtract(dash.dir.multiply(0.8)), dash.dir, length, HarvestConfig.BLITZ_WIDTH)) {
			if (!dash.hit.add(target.getUuid())) {
				continue;
			}
			if (strike(world, owner, dash.stack, target, HarvestConfig.BLITZ_DAMAGE, HarvestConfig.BLITZ_PIERCE, 1) && target.isAlive()) {
				bleed(world, owner, dash.stack, target);
				Vec3d side = HarvestPhantoms.left(dash.dir);
				target.setVelocity(side.x * 0.4 + dash.dir.x * 0.3, 0.25, side.z * 0.4 + dash.dir.z * 0.3);
				target.velocityModified = true;
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 8, 0.3, 0.4, 0.3, 0.0);
				ShearSkills.play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 0.9F, 0.7F);
			}
		}
		dash.last = now;
		if (age <= HarvestConfig.BLITZ_TICKS) {
			HarvestPhantoms.blitz(world, owner, dash.dir, age);
			world.spawnParticles(ParticleTypes.LARGE_SMOKE, now.x, now.y + 0.9, now.z, 4, 0.35, 0.5, 0.35, 0.02);
			world.spawnParticles(ParticleTypes.SQUID_INK, now.x, now.y + 0.9, now.z, 3, 0.3, 0.5, 0.3, 0.05);
			world.spawnParticles(ParticleTypes.SOUL, now.x, now.y + 0.9, now.z, 2, 0.3, 0.5, 0.3, 0.03);
			if (age % 2 == 0) {
				ShearSkills.play(world, now, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9F, 0.5F + age * 0.08F);
			}
			return true;
		}
		owner.setVelocity(dash.dir.x * 0.1, v.y, dash.dir.z * 0.1);
		owner.velocityModified = true;
		HitFeel.shake(owner, dash.hit.isEmpty() ? 0.4F : 1.0F);
		return false;
	}

	/** 스킬 3: 영혼 수확 파동. 쌓인 스택의 절반을 해방해 사방으로 낫을 흩뿌리고, 맞힌 수만큼 체력을 되찾는다. */
	private static boolean nova(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		if (state.stacks < HarvestConfig.NOVA_MIN) {
			player.sendMessage(Text.translatable("message.fryingpan.harvest_nova_need", HarvestConfig.NOVA_MIN).formatted(Formatting.GRAY), true);
			return false;
		}
		List<LivingEntity> targets = PurgatorySkills.around(world, player, player.getPos(), HarvestConfig.NOVA_RADIUS);
		if (targets.isEmpty()) {
			player.sendMessage(Text.translatable("message.fryingpan.harvest_nothing").formatted(Formatting.GRAY), true);
			return false;
		}
		int spent = Math.max(1, Math.round(state.stacks * HarvestConfig.NOVA_SPEND));
		float damage = HarvestConfig.NOVA_BASE + HarvestConfig.NOVA_PER_STACK * spent;
		state.busyUntil = now(player) + 8;
		send(player, HarvestAnim.NOVA);
		int hits = 0;
		for (LivingEntity target : targets) {
			Stuns.free(target);
			if (strike(world, player, stack, target, damage * 0.5F, damage * 0.5F, 0) && target.isAlive()) {
				hits++;
				Vec3d away = target.getPos().subtract(player.getPos());
				Strikes.knockback(world, player, stack, target, 0.7, away.x, away.z);
				world.spawnParticles(ParticleTypes.SOUL, target.getX(), target.getBodyY(0.5), target.getZ(), 10, 0.3, 0.5, 0.3, 0.12);
				world.spawnParticles(CleaverFx.RED, target.getX(), target.getBodyY(0.5), target.getZ(), 8, 0.3, 0.5, 0.3, 0.0);
			} else if (!target.isAlive()) {
				hits++;
			}
		}
		spendStacks(player, spent);
		player.heal(Math.min(HarvestConfig.NOVA_HEAL_CAP, HarvestConfig.NOVA_HEAL * hits));
		HarvestPhantoms.nova(world, player, HarvestConfig.NOVA_RADIUS, 8);
		LegendFx.shockwave(world, player.getPos(), HarvestConfig.NOVA_RADIUS, 6, 0.4, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SCULK_SOUL);
		LegendFx.pillar(world, player.getPos(), 5.0, 0.4, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SOUL);
		LegendFx.burst(world, player.getPos().add(0.0, 1.0, 0.0), 40, 0.5, ParticleTypes.SOUL);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.0F, 1.3F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.2F, 0.5F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_WITHER_SPAWN, 0.4F, 1.4F);
		HitFeel.shake(player, 1.2F);
		return true;
	}

	/** 스킬 4: 기근의 족쇄. 앞쪽 땅을 뚫고 낫들이 솟아올라 범위 안의 적을 묶고 약하게 만든다. */
	private static boolean fetter(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		Vec3d center = player.getPos().add(HarvestPhantoms.forward(player).multiply(HarvestConfig.FETTER_DISTANCE));
		state.busyUntil = now + 8;
		send(player, HarvestAnim.FETTER);
		HarvestPhantoms.fetters(world, center, HarvestConfig.FETTER_RADIUS, HarvestConfig.FETTER_DELAY, HarvestConfig.FETTER_STUN);
		LegendFx.shockwave(world, center, HarvestConfig.FETTER_RADIUS, 4, 0.15, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SCULK_SOUL);
		ShearSkills.play(world, center, SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, 1.2F, 0.5F);
		ShearSkills.play(world, center, SoundEvents.BLOCK_CHAIN_PLACE, 1.0F, 0.5F);
		DELAYED.add(new Delayed(now + HarvestConfig.FETTER_DELAY, () -> {
			if (!player.isAlive() || player.getWorld() != world) {
				return;
			}
			for (LivingEntity target : PurgatorySkills.around(world, player, center, HarvestConfig.FETTER_RADIUS)) {
				Stuns.free(target);
				if (strike(world, player, stack, target, HarvestConfig.FETTER_DAMAGE * 0.5F, HarvestConfig.FETTER_DAMAGE * 0.5F, 1) && target.isAlive()) {
					Stuns.stun(world, target, HarvestConfig.FETTER_STUN);
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, HarvestConfig.FETTER_SLOW, 3, false, true, true));
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, HarvestConfig.FETTER_SLOW, 1, false, true, false));
					bleed(world, player, stack, target);
					world.spawnParticles(ParticleTypes.SOUL, target.getX(), target.getBodyY(0.5), target.getZ(), 10, 0.3, 0.6, 0.3, 0.08);
				}
			}
			LegendFx.pillar(world, center, 5.0, HarvestConfig.FETTER_RADIUS * 0.4, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SCULK_SOUL);
			LegendFx.burst(world, center.add(0.0, 0.6, 0.0), 30, 0.5, ParticleTypes.SOUL);
			LegendFx.slam(world, center, 0.8F);
			HitFeel.shake(player, 1.0F);
		}));
		return true;
	}

	/** 스킬 5: 풍요의 역전. 영혼의 기운을 몸에 두르고 낫을 궤도에 띄운다. 공격이 빨라지고 흡수가 커지며, 참격마다 낫 검기가 나간다. */
	private static boolean inversion(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + 8;
		state.inversionUntil = now + HarvestConfig.INVERSION_TICKS;
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, HarvestConfig.INVERSION_TICKS, 1, false, true, true));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, HarvestConfig.INVERSION_TICKS, 1, false, true, true));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, HarvestConfig.INVERSION_TICKS, 1, false, true, true));
		addStacks(player, stack, 2);
		send(player, HarvestAnim.INVERSION);
		HarvestPhantoms.orbit(world, player, HarvestConfig.INVERSION_TICKS + 4);
		LegendFx.pillar(world, player.getPos(), 6.0, 0.5, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SOUL);
		LegendFx.shockwave(world, player.getPos(), 6.0, 5, 0.2, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SCULK_SOUL);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.2F, 0.6F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_WITHER_SPAWN, 0.5F, 1.2F);
		HitFeel.shake(player, 0.9F);
		player.sendMessage(Text.translatable("message.fryingpan.harvest_inversion").formatted(Formatting.DARK_RED, Formatting.BOLD), true);
		return true;
	}

	// ------------------------------------------------------------ 겉모습

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return HarvestItem.PLAIN;
		}
		if (HarvestFinale.isActive(player)) {
			return HarvestItem.REAPING;
		}
		return inverting(player) || stacks(player) >= 6 ? HarvestItem.RIPE : HarvestItem.PLAIN;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.BANQUET_HARVESTER)) {
			HarvestItem.setLook(held, lookOf(player, held));
		}
	}

	// ------------------------------------------------------------ 시험과 정리

	public static String zones() {
		return CURSES.size() + " curses " + BLITZES.size() + " blitzes " + DELAYED.size() + " delayed";
	}

	static void clear() {
		CURSES.clear();
		BLITZES.clear();
		DELAYED.clear();
		STATES.values().forEach(state -> {
			state.hitAt = -1;
			state.busyUntil = 0;
			state.inversionUntil = 0;
			state.stacks = 0;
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

	// ------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		for (Delayed delayed : List.copyOf(DELAYED)) {
			if (now >= delayed.at()) {
				DELAYED.remove(delayed);
				delayed.task().run();
			}
		}
		for (Blitz dash : List.copyOf(BLITZES.values())) {
			if (!blitzTick(dash)) {
				BLITZES.remove(dash.owner.getUuid(), dash);
			}
		}
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new HarvestStatePayload(0, HarvestConfig.MAX_STACK, 0, List.of(0, 0, 0, 0, 0, 0)));
				continue;
			}
			boolean held = usable(player);
			if (held && !state.wasHeld) {
				state.dirty = true;
			}
			state.wasHeld = held;
			if (state.stacks > 0 && now >= state.nextDecay) { // 오래 베지 않으면 스택이 하나씩 흩어진다.
				state.stacks--;
				state.nextDecay = now + HarvestConfig.STACK_DECAY;
				state.dirty = true;
				refresh(player);
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (held && player.getMainHandStack() == state.swingStack) {
					reap(world, state);
				}
			}
			if (state.inversionUntil > 0 && now >= state.inversionUntil) {
				state.inversionUntil = 0;
				state.dirty = true;
				refresh(player);
			}
			if (held && now % 4 == 0) { // 낫 둘레에 떠도는 영혼: 스택이 높을수록 많이
				int souls = Math.min(3, state.stacks / 3);
				if (souls > 0) {
					double a = now * 0.2;
					world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX() + Math.cos(a) * 0.9, player.getY() + 1.0,
							player.getZ() + Math.sin(a) * 0.9, souls, 0.1, 0.3, 0.1, 0.01);
				}
			}
			if (state.dirty && held) {
				state.dirty = false;
				List<Integer> cooldowns = new ArrayList<>();
				for (int i = 0; i < 5; i++) {
					cooldowns.add(Math.max(0, state.ready[i] - now));
				}
				cooldowns.add(SkillCooldowns.remaining(player, FryingPanMod.BANQUET_HARVESTER));
				toSelf(player, new HarvestStatePayload(state.stacks, maxStacks(player.getMainHandStack()),
						Math.max(0, state.inversionUntil - now), cooldowns));
			}
		}
		for (Curse curse : List.copyOf(CURSES.values())) {
			LivingEntity target = curse.target;
			if (target.isRemoved() || !target.isAlive() || !(target.getWorld() instanceof ServerWorld world)
					|| (curse.markUntil <= now && curse.bleedUntil <= now)) {
				CURSES.remove(target.getUuid(), curse);
				continue;
			}
			if (curse.bleedUntil > now && now >= curse.nextBleed) { // 지속 출혈: 방어구를 무시한다.
				curse.nextBleed = now + HarvestConfig.BLEED_EVERY;
				float amount = HarvestConfig.BLEED_DAMAGE * (1.0F + HarvestConfig.STACK_POWER * stacks(curse.owner));
				ShearSkills.pierce(world, curse.owner, target, HARVEST_DAMAGE, amount);
				world.spawnParticles(CleaverFx.RED, target.getX(), target.getBodyY(0.5), target.getZ(), 4, 0.25, 0.4, 0.25, 0.0);
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new HarvestAnimPayload(player.getId(), anim);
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
