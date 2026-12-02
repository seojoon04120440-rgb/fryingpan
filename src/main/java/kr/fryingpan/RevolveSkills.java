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
import net.minecraft.entity.projectile.ProjectileEntity;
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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * 만찬의 쌍카빙. 밤의 절단기와 새벽의 절단기가 번갈아 적을 베면 교차 스택이 쌓이고, 스택이 높을수록 두 칼날이 빠르고 날카로워진다.
 * 밤의 칼날은 방어구를 무시하는 절단과 출혈을, 새벽의 칼날은 출혈한 적에게 묵직한 마무리를 남긴다.
 */
public final class RevolveSkills {
	public static final int MARK = 0;
	public static final int STEP = 1;
	public static final int WHIRL = 2;
	public static final int RAIN = 3;
	public static final int TRANCE = 4;
	public static final int FINISH = 5;
	public static final String[] NAMES = { "mark", "step", "whirl", "rain", "trance", "finale" };

	static final RegistryKey<DamageType> REVOLVE_DAMAGE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("revolve"));

	private static final class State {
		PlayerEntity player;
		int stacks;
		int stackEnd;
		int nextDecay;
		int swingReadyAt;
		int hitAt = -1;
		boolean alt = true; // true 면 이번 휘두르기는 새벽의 절단기 (처음엔 true 로 시작해 첫 휘두르기가 밤의 칼날)
		int swings;
		ItemStack swingStack;
		int busyUntil;
		int tranceUntil;
		boolean wasHeld;
		boolean dirty = true;
		final int[] ready = new int[5];
	}

	/** 표식과 출혈: 적 하나에 걸린 쌍검의 저주 */
	private static final class Curse {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int markUntil;
		int bleedUntil;
		int nextBleed;
	}

	private static final class Step {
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
	private static final Map<UUID, Step> STEPS = new HashMap<>();
	private static final List<Delayed> DELAYED = new ArrayList<>();

	private RevolveSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(RevolveSkills::tick);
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
				&& player.getMainHandStack().isOf(FryingPanMod.REVOLVING_SCYTHE);
	}

	private static int now(PlayerEntity player) {
		return player.getServer() == null ? 0 : player.getServer().getTicks();
	}

	// ------------------------------------------------------------ 교차 스택

	static int maxStacks(ItemStack stack) {
		return RevolveConfig.MAX_STACK + RevolveConfig.TEMPO_STACK * KitchenEnchants.level(stack, KitchenEnchants.CYCLE_TEMPO);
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
		state.stackEnd = now(player) + RevolveConfig.STACK_HOLD
				+ RevolveConfig.TEMPO_HOLD * KitchenEnchants.level(stack, KitchenEnchants.CYCLE_TEMPO);
		state.nextDecay = state.stackEnd;
		state.dirty = true;
		refresh(player);
	}

	static void spendStacks(PlayerEntity player, int amount) {
		State state = state(player);
		state.stacks = Math.max(0, state.stacks - amount);
		state.dirty = true;
		refresh(player);
	}

	public static boolean trancing(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && now(player) < state.tranceUntil;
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
			curse.nextBleed = now + RevolveConfig.BLEED_EVERY;
		}
		curse.bleedUntil = Math.max(curse.bleedUntil, now + RevolveConfig.BLEED_TICKS);
	}

	static void applyMark(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target) {
		Curse curse = curse(owner, stack, target);
		int now = world.getServer().getTicks();
		boolean fresh = curse.markUntil <= now;
		curse.markUntil = now + RevolveConfig.MARK_TICKS;
		if (curse.bleedUntil <= now) {
			curse.nextBleed = now + RevolveConfig.BLEED_EVERY;
		}
		curse.bleedUntil = Math.max(curse.bleedUntil, now + RevolveConfig.MARK_TICKS);
		if (fresh) {
			RevolvePhantoms.mark(world, target, RevolveConfig.MARK_TICKS);
		}
		world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getBodyY(0.7), target.getZ(), 6, 0.3, 0.5, 0.3, 0.04);
	}

	/** 남은 출혈을 한꺼번에 거두어 그 횟수를 돌려준다. */
	static int takeBleed(LivingEntity target) {
		Curse curse = CURSES.get(target.getUuid());
		if (curse == null || curse.target != target) {
			return 0;
		}
		int now = now(curse.owner);
		int left = Math.max(0, (curse.bleedUntil - now) / RevolveConfig.BLEED_EVERY);
		curse.bleedUntil = 0;
		return left;
	}

	// ------------------------------------------------------------ 피해

	/**
	 * base 는 방어구에 깎이는 피해, pierce 는 방어구를 무시하는 절단 피해. 맞았으면 true.
	 * gain 만큼 스택이 쌓이고, 처치하면 1 더 쌓인다. 표식 대상은 더 아프고 절단이 한 번 더 들어간다.
	 */
	static boolean strike(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float base, float pierce,
			int gain) {
		boolean marked = marked(target);
		float before = target.getHealth();
		float mult = (1.0F + RevolveConfig.STACK_POWER * stacks(player)) * (marked ? 1.0F + RevolveConfig.MARK_BOOST : 1.0F);
		float edge = RevolveConfig.EDGE_PER_LEVEL * KitchenEnchants.level(stack, KitchenEnchants.CRESCENT_EDGE);
		boolean hit = false;
		if (base > 0.0F) {
			target.timeUntilRegen = 0;
			hit = Strikes.hit(world, player, stack, target, base * mult + edge);
			if (!hit) {
				return false; // 방패에 막혔다.
			}
		}
		float cut = pierce * mult + edge * 0.5F + (marked ? RevolveConfig.MARK_CUT : 0.0F);
		if (target.isAlive() && cut > 0.0F) {
			Strikes.weapon = stack;
			hit |= ShearSkills.pierce(world, player, target, REVOLVE_DAMAGE, cut);
			Strikes.weapon = null;
		}
		if (hit) {
			float dealt = Math.max(0.0F, before - (target.isAlive() ? target.getHealth() : 0.0F));
			float rate = (RevolveConfig.LEECH + RevolveConfig.LEECH_PER_STACK * stacks(player)
					+ RevolveConfig.RING_LEECH * KitchenEnchants.level(stack, KitchenEnchants.FAMISHED_RING)) * leechMult
					* (trancing(player) ? 2.0F : 1.0F);
			player.heal(Math.min(RevolveConfig.LEECH_CAP, dealt * rate));
			addStacks(player, stack, gain + (target.isAlive() ? 0 : 1));
		}
		return hit;
	}

	/** 영혼을 되감는 날로 벨 때의 흡혈 배율 */
	private static float leechMult = 1.0F;

	/** 시선 방향으로 가장 가까운 대상 */
	private static List<LivingEntity> sight(ServerWorld world, PlayerEntity player, double range, double angle) {
		Vec3d eye = player.getEyePos();
		return ShearSkills.front(world, player, range, angle).stream()
				.sorted(Comparator.comparingDouble(target -> target.squaredDistanceTo(eye))).toList();
	}

	private static void bloodAt(ServerWorld world, LivingEntity target, int amount) {
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, amount, 0.3, 0.4, 0.3, 0.0);
		world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 3, 0.3, 0.4, 0.3, 0.1);
	}

	// ------------------------------------------------------------ 좌클릭: 쌍날 연속 카빙

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| RevolveFinale.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt || now < state.busyUntil) {
			return;
		}
		int interval = trancing(player) ? RevolveConfig.TRANCE_INTERVAL
				: Math.max(RevolveConfig.MIN_INTERVAL, RevolveConfig.INTERVAL - state.stacks / 3);
		state.swingReadyAt = now + interval - 1;
		state.hitAt = now + RevolveConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.alt = !state.alt;
		send(player, state.alt ? RevolveAnim.SLASH_DAWN : RevolveAnim.SLASH_NIGHT);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_THROW, 0.8F, state.alt ? 1.5F : 1.2F);
	}

	private static void reap(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		boolean dawn = state.alt;
		double range = RevolveConfig.SWEEP_RANGE + RevolveConfig.RANGE_PER_STACK * state.stacks;
		Vec3d eye = player.getEyePos();
		Vec3d tip = eye.add(player.getRotationVector().multiply(2.2)).add(0.0, -0.5, 0.0);
		boolean hitAny = false;
		boolean tranced = trancing(player);
		float carving = RevolveConfig.BLEED_BONUS * KitchenEnchants.level(stack, KitchenEnchants.FAMISHED_RING);
		for (LivingEntity target : ShearSkills.front(world, player, range, RevolveConfig.SWEEP_ANGLE)) {
			boolean opened = bleeding(target);
			boolean hit;
			if (dawn) { // 영혼을 되감는 날: 묵직한 한 번, 흡혈이 두 배. 이미 출혈 중인 적에게는 마무리 절단이 더해진다.
				leechMult = RevolveConfig.DAWN_LEECH;
				hit = strike(world, player, stack, target, RevolveConfig.DAWN_DAMAGE,
						RevolveConfig.DAWN_PIERCE + (opened ? 2.5F + carving : 0.0F), 1);
				leechMult = 1.0F;
			} else {    // 숨통을 베는 날: 방어구를 무시하는 절단과 출혈
				hit = strike(world, player, stack, target, RevolveConfig.NIGHT_DAMAGE, RevolveConfig.NIGHT_PIERCE, 1);
				if (hit && target.isAlive()) {
					bleed(world, player, stack, target);
				}
			}
			if (hit && target.isAlive()) {
				if (tranced) { // 끝없는 윤회: 반투명 양날낫이 같은 자리를 한 번 더 벤다.
					target.timeUntilRegen = 0;
					strike(world, player, stack, target, 0.0F, RevolveConfig.NIGHT_PIERCE, 0);
				}
				Strikes.knockback(world, player, stack, target, 0.25, target.getX() - player.getX(), target.getZ() - player.getZ());
				bloodAt(world, target, 5);
				hitAny = true;
			} else if (!target.isAlive()) {
				hitAny = true;
			}
		}
		state.swings++;
		RevolvePhantoms.slash(world, player, dawn, state.stacks);
		if (state.swings % RevolveConfig.ECHO_EVERY == 0) { // 윤회 회전타: 양날낫 잔상이 앞을 한 번 더 휘돈다.
			RevolvePhantoms.echo(world, player);
			for (LivingEntity target : ShearSkills.front(world, player, range, RevolveConfig.SWEEP_ANGLE)) {
				target.timeUntilRegen = 0;
				strike(world, player, stack, target, 0.0F, RevolveConfig.ECHO_PIERCE, 0);
				bloodAt(world, target, 4);
			}
			ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.0F, 1.3F);
		}
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 1, 0.0, 0.0, 0.0, 0.0);
		ShearSkills.play(world, tip, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9F, dawn ? 1.6F : 1.2F);
		ShearSkills.play(world, tip, SoundEvents.ITEM_TRIDENT_HIT, 0.5F, dawn ? 1.7F : 1.1F);
		if (hitAny) {
			HitFeel.shake(player, 0.6F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 윤회 낫 투척

	private static final class Fling {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d from;
		Vec3d dir;
		Vec3d turn;
		Vec3d pos;
		int age;
		Phantoms.Ghost ghost;
		final Set<UUID> hit = new HashSet<>();
	}

	private static final Map<UUID, Fling> FLINGS = new HashMap<>();

	private static double ease(double t) {
		double c = Math.max(0.0, Math.min(1.0, t));
		return 1.0 - Math.pow(1.0 - c, 3.0);
	}

	/** 양날낫을 수평으로 회전시키며 앞으로 던진다. 경로의 적을 베고, 부메랑처럼 되돌아온다. */
	static boolean cross(ServerWorld world, PlayerEntity player) {
		if (!usable(player) || RevolveFinale.isActive(player) || player.hasVehicle() || FLINGS.containsKey(player.getUuid())) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		ItemStack stack = player.getMainHandStack();
		if (now < state.busyUntil || player.getItemCooldownManager().isCoolingDown(stack)) {
			return false;
		}
		player.getItemCooldownManager().set(stack, RevolveConfig.CROSS_COOLDOWN);
		state.hitAt = -1;
		state.busyUntil = now + 4;
		Fling fling = new Fling();
		fling.owner = player;
		fling.world = world;
		fling.stack = stack;
		fling.dir = HarvestPhantoms.forward(player);
		fling.from = player.getPos().add(0.0, 1.2, 0.0).add(fling.dir.multiply(1.2));
		fling.turn = fling.from.add(fling.dir.multiply(RevolveConfig.THROW_RANGE));
		fling.pos = fling.from;
		fling.ghost = RevolvePhantoms.thrown(world, fling.from, RevolveConfig.THROW_OUT + RevolveConfig.THROW_BACK + 6, () -> fling.pos);
		FLINGS.put(player.getUuid(), fling);
		send(player, RevolveAnim.CROSS);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_THROW, 1.0F, 0.7F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PHANTOM_SWOOP, 0.9F, 0.8F);
		return true;
	}

	private static boolean flingTick(Fling fling) {
		PlayerEntity owner = fling.owner;
		ServerWorld world = fling.world;
		if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != world) {
			fling.ghost.kill();
			return false;
		}
		int age = ++fling.age;
		int out = RevolveConfig.THROW_OUT;
		Vec3d home = owner.getPos().add(0.0, 1.2, 0.0);
		boolean outbound = age <= out;
		if (outbound) {
			fling.pos = fling.from.add(fling.dir.multiply(RevolveConfig.THROW_RANGE * ease(age / (double) out)));
		} else {
			double t = (age - out) / (double) RevolveConfig.THROW_BACK;
			fling.pos = fling.turn.add(home.subtract(fling.turn).multiply(ease(t)));
		}
		if (age == out + 1) {
			fling.hit.clear();
		}
		boolean hitAny = false;
		for (LivingEntity target : PurgatorySkills.around(world, owner, fling.pos, RevolveConfig.THROW_RADIUS)) {
			if (!fling.hit.add(target.getUuid())) {
				continue;
			}
			if (strike(world, owner, fling.stack, target, RevolveConfig.THROW_DAMAGE, RevolveConfig.THROW_PIERCE, 1) && target.isAlive()) {
				bleed(world, owner, fling.stack, target);
				Vec3d toward = (outbound ? fling.dir : home.subtract(target.getPos()).normalize()).multiply(0.45);
				target.setVelocity(toward.x, 0.1, toward.z);
				target.velocityModified = true;
				bloodAt(world, target, 6);
				hitAny = true;
			}
		}
		world.spawnParticles(CleaverFx.RED, fling.pos.x, fling.pos.y, fling.pos.z, 2, 0.5, 0.2, 0.5, 0.0);
		if (age % 3 == 0) {
			ShearSkills.play(world, fling.pos, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7F, 0.7F + 0.05F * (age % 6));
		}
		if (hitAny) {
			HitFeel.shake(owner, 0.6F);
		}
		if (age >= out + RevolveConfig.THROW_BACK) {
			addStacks(owner, fling.stack, RevolveConfig.THROW_CATCH_STACK);
			ShearSkills.play(world, owner.getPos(), SoundEvents.ITEM_TRIDENT_RETURN, 1.0F, 0.8F);
			ShearSkills.play(world, owner.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.0F, 0.6F);
			fling.ghost.kill();
			return false;
		}
		return true;
	}

	// ------------------------------------------------------------ 전용 키 스킬 5개 (전설 무기 공용 키 슬롯)

	static void skill(PlayerEntity player, int index) {
		if (index == FINISH) {
			RevolveFinale.tryStart(player);
			return;
		}
		if (index < 0 || index > TRANCE || !(player.getWorld() instanceof ServerWorld world) || !usable(player)
				|| RevolveFinale.isActive(player) || TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.busyUntil) {
			return;
		}
		int left = state.ready[index] - now;
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.revolve_wait",
					Text.translatable("skill.fryingpan.revolve_" + NAMES[index]), (left + 19) / 20).formatted(Formatting.GRAY), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		boolean done = switch (index) {
			case MARK -> mark(world, player, state, stack);
			case STEP -> step(world, player, state, stack);
			case WHIRL -> whirl(world, player, state, stack);
			case RAIN -> rain(world, player, state, stack);
			default -> trance(world, player, state, stack);
		};
		if (!done) {
			return;
		}
		state.ready[index] = now + RevolveConfig.COOLDOWN[index];
		state.dirty = true;
		refresh(player);
	}

	/** Z 자정의 틈새 표식: 시선 끝의 대상과 둘레의 적의 급소에 쌍검 표식을 새긴다. */
	private static boolean mark(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		List<LivingEntity> sight = sight(world, player, RevolveConfig.MARK_RANGE, RevolveConfig.MARK_AIM);
		if (sight.isEmpty()) {
			player.sendMessage(Text.translatable("message.fryingpan.revolve_no_mark").formatted(Formatting.GRAY), true);
			return false;
		}
		LivingEntity main = sight.get(0);
		Set<LivingEntity> marked = new LinkedHashSet<>();
		marked.add(main);
		marked.addAll(PurgatorySkills.around(world, player, main.getPos(), RevolveConfig.MARK_SPLASH));
		for (LivingEntity target : marked) {
			applyMark(world, player, stack, target);
		}
		state.busyUntil = now(player) + 6;
		send(player, RevolveAnim.MARK);
		Vec3d at = main.getPos();
		LegendFx.shockwave(world, at, RevolveConfig.MARK_SPLASH, 4, 0.15, ParticleTypes.SOUL_FIRE_FLAME, CleaverFx.RED);
		LegendFx.pillar(world, at, 4.0, 0.3, ParticleTypes.SOUL_FIRE_FLAME, CleaverFx.RED);
		ShearSkills.play(world, at, SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, 1.0F, 1.2F);
		ShearSkills.play(world, at, SoundEvents.BLOCK_BELL_USE, 0.8F, 1.3F);
		HitFeel.shake(player, 0.5F);
		return true;
	}

	/** X 여명의 그림자 순보: 쌍검 잔상을 남기며 앞으로 치고 나가 길 위의 적을 두 번씩 벤다. */
	private static boolean step(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		Step dash = new Step();
		dash.owner = player;
		dash.world = world;
		dash.stack = stack;
		dash.dir = HarvestPhantoms.forward(player);
		dash.last = player.getPos();
		STEPS.put(player.getUuid(), dash);
		state.busyUntil = now(player) + RevolveConfig.STEP_TICKS + 5;
		send(player, RevolveAnim.STEP);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 1.1F, 1.2F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, 0.7F, 1.6F);
		return true;
	}

	private static boolean stepTick(Step dash) {
		PlayerEntity owner = dash.owner;
		ServerWorld world = dash.world;
		if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != world) {
			return false;
		}
		int age = ++dash.age;
		Vec3d v = owner.getVelocity();
		owner.setVelocity(dash.dir.x * RevolveConfig.STEP_SPEED, Math.max(v.y, 0.0), dash.dir.z * RevolveConfig.STEP_SPEED);
		owner.velocityModified = true;
		Vec3d now = owner.getPos();
		Vec3d span = now.subtract(dash.last);
		double length = Math.max(2.2, span.length() + 1.6);
		for (LivingEntity target : PurgatorySkills.lane(world, owner, dash.last.subtract(dash.dir.multiply(0.8)), dash.dir, length, RevolveConfig.STEP_WIDTH)) {
			if (!dash.hit.add(target.getUuid())) {
				continue;
			}
			if (strike(world, owner, dash.stack, target, RevolveConfig.STEP_DAMAGE, RevolveConfig.STEP_PIERCE, 1) && target.isAlive()) {
				target.timeUntilRegen = 0;
				strike(world, owner, dash.stack, target, 0.0F, RevolveConfig.STEP_PIERCE, 1); // 두 번째 칼
				bleed(world, owner, dash.stack, target);
				Vec3d side = HarvestPhantoms.left(dash.dir);
				target.setVelocity(side.x * 0.35 + dash.dir.x * 0.25, 0.2, side.z * 0.35 + dash.dir.z * 0.25);
				target.velocityModified = true;
				bloodAt(world, target, 8);
				ShearSkills.play(world, target.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 0.9F, 1.5F);
			}
		}
		dash.last = now;
		if (age <= RevolveConfig.STEP_TICKS) {
			RevolvePhantoms.step(world, owner, dash.dir, age);
			world.spawnParticles(ParticleTypes.SQUID_INK, now.x, now.y + 0.9, now.z, 3, 0.3, 0.5, 0.3, 0.04);
			world.spawnParticles(CleaverFx.RED, now.x, now.y + 0.9, now.z, 2, 0.3, 0.5, 0.3, 0.03);
			if (age % 2 == 0) {
				ShearSkills.play(world, now, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 1.0F + age * 0.08F);
			}
			return true;
		}
		owner.setVelocity(dash.dir.x * 0.1, v.y, dash.dir.z * 0.1);
		owner.velocityModified = true;
		HitFeel.shake(owner, dash.hit.isEmpty() ? 0.3F : 0.9F);
		return false;
	}

	/** V 쌍날 칼날 폭풍: 쌍검 고리가 둘레를 고속으로 돌며 적을 끌어당기고 연속으로 벤다. 날아오는 투사체도 쳐낸다. */
	private static boolean whirl(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		int total = RevolveConfig.WHIRL_PULSES * RevolveConfig.WHIRL_EVERY;
		state.busyUntil = now + 8;
		send(player, RevolveAnim.WHIRL);
		RevolvePhantoms.whirl(world, player, RevolveConfig.WHIRL_RADIUS, total + 6);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_3, 1.0F, 1.3F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 1.0F, 1.2F);
		for (int i = 0; i < RevolveConfig.WHIRL_PULSES; i++) {
			int pulse = i;
			DELAYED.add(new Delayed(now + 2 + i * RevolveConfig.WHIRL_EVERY, () -> whirlPulse(world, player, stack, pulse)));
		}
		return true;
	}

	private static void whirlPulse(ServerWorld world, PlayerEntity player, ItemStack stack, int pulse) {
		if (!player.isAlive() || player.getWorld() != world || player.getMainHandStack() != stack) {
			return;
		}
		Vec3d center = player.getPos();
		boolean pull = pulse % 2 == 0; // 번갈아 끌어당기고 밀어낸다.
		int hits = 0;
		for (LivingEntity target : PurgatorySkills.around(world, player, center, RevolveConfig.WHIRL_RADIUS)) {
			target.timeUntilRegen = 0;
			if (!strike(world, player, stack, target, RevolveConfig.WHIRL_DAMAGE, RevolveConfig.WHIRL_PIERCE, pulse == 0 ? 1 : 0)) {
				continue;
			}
			hits++;
			if (target.isAlive()) {
				bleed(world, player, stack, target);
				Vec3d toward = center.subtract(target.getPos());
				double flat = Math.max(Math.hypot(toward.x, toward.z), 0.01);
				double speed = RevolveConfig.WHIRL_PULL * (pull ? 1.0 : -0.8);
				target.setVelocity(toward.x / flat * speed, 0.12, toward.z / flat * speed);
				target.velocityModified = true;
				bloodAt(world, target, 4);
			}
		}
		Box box = new Box(center.x - RevolveConfig.WHIRL_RADIUS, center.y - 1.0, center.z - RevolveConfig.WHIRL_RADIUS,
				center.x + RevolveConfig.WHIRL_RADIUS, center.y + 3.0, center.z + RevolveConfig.WHIRL_RADIUS);
		for (ProjectileEntity projectile : world.getEntitiesByClass(ProjectileEntity.class, box, p -> p.getOwner() != player)) {
			world.spawnParticles(CleaverFx.RED, projectile.getX(), projectile.getY(), projectile.getZ(), 6, 0.2, 0.2, 0.2, 0.2);
			projectile.discard();
		}
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y + 1.0, center.z, 2, RevolveConfig.WHIRL_RADIUS * 0.4, 0.2,
				RevolveConfig.WHIRL_RADIUS * 0.4, 0.0);
		ShearSkills.play(world, center, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9F, 0.9F + 0.08F * (pulse % 4));
		if (hits > 0) {
			HitFeel.shake(player, 0.5F);
		}
	}

	/** G 새벽의 검우 강하: 지정한 범위 상공에서 쌍검이 폭우처럼 세 번 내리꽂혀 적을 관통하고 묶는다. */
	private static boolean rain(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		List<LivingEntity> sight = sight(world, player, RevolveConfig.MARK_RANGE, RevolveConfig.MARK_AIM);
		Vec3d center = sight.isEmpty()
				? player.getPos().add(HarvestPhantoms.forward(player).multiply(RevolveConfig.RAIN_DISTANCE))
				: sight.get(0).getPos();
		state.busyUntil = now + 8;
		send(player, RevolveAnim.RAIN);
		LegendFx.shockwave(world, center, RevolveConfig.RAIN_RADIUS, 4, 0.15, ParticleTypes.SOUL_FIRE_FLAME, CleaverFx.RED);
		ShearSkills.play(world, center, SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, 1.2F, 1.4F);
		for (int i = 0; i < RevolveConfig.RAIN_WAVES.length; i++) {
			int wave = i;
			boolean last = i == RevolveConfig.RAIN_WAVES.length - 1;
			int at = RevolveConfig.RAIN_WAVES[i];
			DELAYED.add(new Delayed(now + Math.max(0, at - 4), () -> RevolvePhantoms.rain(world, center, RevolveConfig.RAIN_RADIUS, wave)));
			DELAYED.add(new Delayed(now + at, () -> {
				if (!player.isAlive() || player.getWorld() != world) {
					return;
				}
				for (LivingEntity target : PurgatorySkills.around(world, player, center, RevolveConfig.RAIN_RADIUS)) {
					target.timeUntilRegen = 0;
					if (strike(world, player, stack, target, RevolveConfig.RAIN_DAMAGE, RevolveConfig.RAIN_PIERCE, wave == 0 ? 1 : 0) && target.isAlive()) {
						bleed(world, player, stack, target);
						if (last) {
							Stuns.free(target);
							Stuns.stun(world, target, RevolveConfig.RAIN_STUN);
							target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, RevolveConfig.RAIN_SLOW, 3, false, true, true));
						}
						bloodAt(world, target, 6);
					}
				}
				LegendFx.burst(world, center.add(0.0, 0.6, 0.0), 14, 0.5, CleaverFx.RED);
				ShearSkills.play(world, center, SoundEvents.ITEM_TRIDENT_HIT_GROUND, 1.0F, 1.2F + 0.1F * wave);
				if (last) {
					LegendFx.slam(world, center, 0.8F);
					HitFeel.shake(player, 0.9F);
				}
			}));
		}
		return true;
	}

	/** B 무아의 연회 각성: 밤과 새벽의 기운을 모두 열어 양옆에 쌍검 환영을 띄운다. 공격이 두 배로 이어진다. */
	private static boolean trance(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + 8;
		state.tranceUntil = now + RevolveConfig.TRANCE_TICKS;
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, RevolveConfig.TRANCE_TICKS, 2, false, true, true));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, RevolveConfig.TRANCE_TICKS, 2, false, true, true));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, RevolveConfig.TRANCE_TICKS, 1, false, true, true));
		addStacks(player, stack, 3);
		send(player, RevolveAnim.TRANCE);
		RevolvePhantoms.orbit(world, player, RevolveConfig.TRANCE_TICKS + 4);
		LegendFx.pillar(world, player.getPos(), 6.0, 0.5, ParticleTypes.SOUL_FIRE_FLAME, CleaverFx.RED);
		LegendFx.shockwave(world, player.getPos(), 6.0, 5, 0.2, ParticleTypes.SOUL_FIRE_FLAME, CleaverFx.RED);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.2F, 1.2F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_BELL_RESONATE, 1.0F, 0.8F);
		HitFeel.shake(player, 0.8F);
		player.sendMessage(Text.translatable("message.fryingpan.revolve_trance").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD), true);
		return true;
	}

	// ------------------------------------------------------------ 겉모습

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return RevolveItem.PLAIN;
		}
		if (RevolveFinale.isActive(player)) {
			return RevolveItem.FINALE;
		}
		return trancing(player) || stacks(player) >= 6 ? RevolveItem.AWAKE : RevolveItem.PLAIN;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.REVOLVING_SCYTHE)) {
			RevolveItem.setLook(held, lookOf(player, held));
		}
	}

	// ------------------------------------------------------------ 시험과 정리

	public static String zones() {
		return CURSES.size() + " curses " + STEPS.size() + " steps " + DELAYED.size() + " delayed";
	}

	static void clear() {
		CURSES.clear();
		STEPS.clear();
		DELAYED.clear();
		FLINGS.values().forEach(f -> f.ghost.kill());
		FLINGS.clear();
		STATES.values().forEach(state -> {
			state.hitAt = -1;
			state.busyUntil = 0;
			state.tranceUntil = 0;
			state.stacks = 0;
			state.swings = 0;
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
		for (Fling fling : List.copyOf(FLINGS.values())) {
			if (!flingTick(fling)) {
				FLINGS.remove(fling.owner.getUuid(), fling);
			}
		}
		for (Step dash : List.copyOf(STEPS.values())) {
			if (!stepTick(dash)) {
				STEPS.remove(dash.owner.getUuid(), dash);
			}
		}
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				toSelf(player, new RevolveStatePayload(0, RevolveConfig.MAX_STACK, 0, List.of(0, 0, 0, 0, 0, 0)));
				continue;
			}
			boolean held = usable(player);
			if (held && !state.wasHeld) {
				state.dirty = true;
			}
			state.wasHeld = held;
			if (state.stacks > 0 && now >= state.nextDecay) { // 오래 베지 않으면 스택이 하나씩 흩어진다.
				state.stacks--;
				state.nextDecay = now + RevolveConfig.STACK_DECAY;
				state.dirty = true;
				refresh(player);
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (held && player.getMainHandStack() == state.swingStack) {
					reap(world, state);
				}
			}
			if (state.tranceUntil > 0 && now >= state.tranceUntil) {
				state.tranceUntil = 0;
				state.dirty = true;
				refresh(player);
			}
			if (held && now % 8 == 0 && state.stacks >= RevolveConfig.SPEED_FROM) { // 윤회 가속: 스택이 높을수록 몸이 가벼워진다.
				int level = Math.min(2, state.stacks / RevolveConfig.SPEED_FROM - 1);
				player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 20, level, true, false, false));
			}
			if (held && now % 4 == 0 && state.stacks >= 3) { // 두 칼날 둘레에 번지는 밤과 새벽의 빛
				double a = now * 0.25;
				world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX() + Math.cos(a) * 0.8, player.getY() + 1.0,
						player.getZ() + Math.sin(a) * 0.8, 1, 0.1, 0.3, 0.1, 0.01);
				world.spawnParticles(CleaverFx.RED, player.getX() - Math.cos(a) * 0.8, player.getY() + 1.0,
						player.getZ() - Math.sin(a) * 0.8, 1, 0.1, 0.3, 0.1, 0.01);
			}
			if (state.dirty && held) {
				state.dirty = false;
				List<Integer> cooldowns = new ArrayList<>();
				for (int i = 0; i < 5; i++) {
					cooldowns.add(Math.max(0, state.ready[i] - now));
				}
				cooldowns.add(SkillCooldowns.remaining(player, FryingPanMod.REVOLVING_SCYTHE));
				toSelf(player, new RevolveStatePayload(state.stacks, maxStacks(player.getMainHandStack()),
						Math.max(0, state.tranceUntil - now), cooldowns));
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
				curse.nextBleed = now + RevolveConfig.BLEED_EVERY;
				float base = RevolveConfig.BLEED_DAMAGE + RevolveConfig.BLEED_BONUS * KitchenEnchants.level(curse.stack, KitchenEnchants.FAMISHED_RING);
				float amount = base * (1.0F + RevolveConfig.STACK_POWER * stacks(curse.owner));
				ShearSkills.pierce(world, curse.owner, target, REVOLVE_DAMAGE, amount);
				world.spawnParticles(CleaverFx.RED, target.getX(), target.getBodyY(0.5), target.getZ(), 3, 0.25, 0.4, 0.25, 0.0);
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new RevolveAnimPayload(player.getId(), anim);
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
