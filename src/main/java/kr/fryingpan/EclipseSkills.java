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
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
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
import net.minecraft.world.World;

/**
 * 백식의 해체도: 태양을 품은 식칼. 칼집에서 뽑아 긴 공간 단절 참격을 긋고 바로 납도하면, 벤 자리에 남은 균열이
 * 납도 순간 백은·황금빛으로 터진다. 개기일식이 내려앉은 동안에는 실제 하늘의 태양이 검은 원반과 코로나로 바뀌고,
 * 동굴과 지하까지 환하게 밝아지며, 일식을 직시한 적은 눈이 멀고 백열에 타들어 간다.
 */
public final class EclipseSkills {
	public static final int FLASH = 0;
	public static final int LEAP = 1;
	public static final int VEIL = 2;
	public static final int LID = 3;
	public static final int DESCENT = 4;
	public static final int FINISH = 5;
	public static final String[] NAMES = { "flash", "leap", "veil", "lid", "descent", "finale" };

	static final RegistryKey<DamageType> ECLIPSE_DAMAGE =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("eclipse"));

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
		int drawnUntil;
		int flashUntil;
		int veilUntil;
		int eclipseUntil;
		int lightUntil;
		boolean wasHeld;
		boolean dirty = true;
		final int[] ready = new int[5];
	}

	/** 작열: 백열에 타들어 가는 적 */
	private static final class Scorch {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int until;
		int next;
	}

	/** 허공에 박힌 공간 균열. at 틱에 터진다. */
	private static final class Rift {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d pos;
		int at;
		float damage;
		double radius;
		Phantoms.Ghost ghost;
	}

	/** 우클릭 코로나 호 참격의 반달 파동 */
	private static final class Wave {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d origin;
		Vec3d dir;
		int age;
		float mult;
		Phantoms.Ghost ghost;
		final Set<UUID> hit = new HashSet<>();
	}

	/** X 도약 발도 */
	private static final class Leap {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d dir;
		Vec3d last;
		int age;
		int start;
		int rifts;
		float mult;
		final Set<UUID> hit = new HashSet<>();
	}

	private record Delayed(int at, Runnable task) {
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Map<UUID, Scorch> SCORCHES = new HashMap<>();
	private static final List<Rift> RIFTS = new ArrayList<>();
	private static final List<Wave> WAVES = new ArrayList<>();
	private static final Map<UUID, Leap> LEAPS = new HashMap<>();
	private static final List<Delayed> DELAYED = new ArrayList<>();

	private EclipseSkills() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(EclipseSkills::tick);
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
				&& player.getMainHandStack().isOf(FryingPanMod.ECLIPSE_CLEAVER);
	}

	private static int now(PlayerEntity player) {
		return player.getServer() == null ? 0 : player.getServer().getTicks();
	}

	// ------------------------------------------------------------ 일식 광휘 스택

	static int maxStacks(ItemStack stack) {
		return EclipseConfig.MAX_STACK;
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
		state.stackEnd = now(player) + EclipseConfig.STACK_HOLD;
		state.nextDecay = state.stackEnd;
		state.dirty = true;
	}

	static void spendStacks(PlayerEntity player, int amount) {
		State state = state(player);
		state.stacks = Math.max(0, state.stacks - amount);
		state.dirty = true;
	}

	/** 개기일식이 내려앉아 있는가 (B 개기일식 강림 또는 궁극기) */
	public static boolean eclipsing(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && now(player) < state.eclipseUntil;
	}

	public static boolean flashing(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && now(player) < state.flashUntil;
	}

	// ------------------------------------------------------------ 작열

	public static boolean scorched(LivingEntity target) {
		Scorch scorch = SCORCHES.get(target.getUuid());
		return scorch != null && scorch.target == target && scorch.until > now(scorch.owner);
	}

	static void scorch(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int ticks) {
		if (!target.isAlive()) {
			return;
		}
		Scorch scorch = SCORCHES.get(target.getUuid());
		if (scorch == null || scorch.target != target) {
			scorch = new Scorch();
			scorch.target = target;
			SCORCHES.put(target.getUuid(), scorch);
		}
		scorch.owner = owner;
		scorch.stack = stack;
		int now = world.getServer().getTicks();
		if (scorch.until <= now) {
			scorch.next = now + EclipseConfig.SCORCH_EVERY;
		}
		scorch.until = Math.max(scorch.until, now + ticks);
	}

	// ------------------------------------------------------------ 피해

	/**
	 * base 는 방어구에 깎이는 피해, pierce 는 방어구를 무시하는 백열 피해. 맞았으면 true.
	 * gain 만큼 스택이 쌓이고, 처치하면 1 더 쌓이며 대상은 하얀 재가 되어 흩어진다.
	 */
	static boolean strike(ServerWorld world, PlayerEntity player, ItemStack stack, LivingEntity target, float base, float pierce,
			int gain) {
		float mult = (1.0F + EclipseConfig.STACK_POWER * stacks(player)) * (eclipsing(player) ? EclipseConfig.ECLIPSE_MULT : 1.0F);
		float edge = EclipseConfig.EDGE_PER_LEVEL * KitchenEnchants.level(stack, KitchenEnchants.CORONA_EDGE);
		boolean hit = false;
		if (base > 0.0F) {
			target.timeUntilRegen = 0;
			hit = Strikes.hit(world, player, stack, target, base * mult + edge);
			if (!hit) {
				return false; // 방패에 막혔다.
			}
		}
		float cut = pierce * mult + edge * 0.5F;
		if (target.isAlive() && cut > 0.0F) {
			Strikes.weapon = stack;
			hit |= ShearSkills.pierce(world, player, target, ECLIPSE_DAMAGE, cut);
			Strikes.weapon = null;
		}
		if (hit) {
			if (!target.isAlive()) {
				EclipseFx.ash(world, target.getBoundingBox().getCenter(), 1.0F);
			}
			addStacks(player, stack, gain + (target.isAlive() ? 0 : 1));
		}
		return hit;
	}

	/** 적대적이거나 나를 노리는 상대, 또는 때려도 되는 플레이어 (일식의 눈부심은 가축과 주민을 해치지 않는다) */
	private static boolean foe(PlayerEntity player, LivingEntity target) {
		return target instanceof Monster || target instanceof PlayerEntity
				|| (target instanceof MobEntity mob && mob.getTarget() == player);
	}

	private static List<LivingEntity> sight(ServerWorld world, PlayerEntity player, double range, double angle) {
		Vec3d eye = player.getEyePos();
		return ShearSkills.front(world, player, range, angle).stream()
				.sorted(Comparator.comparingDouble(target -> target.squaredDistanceTo(eye))).toList();
	}

	/** 공간 균열을 허공에 박는다. at 틱에 터져 반경 안을 백열로 태운다. */
	static void placeRift(ServerWorld world, PlayerEntity owner, ItemStack stack, Vec3d pos, Vec3d dir, float roll, float size,
			int at, float damage, double radius) {
		Rift rift = new Rift();
		rift.owner = owner;
		rift.world = world;
		rift.stack = stack;
		rift.pos = pos;
		rift.at = at;
		rift.damage = damage;
		rift.radius = radius;
		rift.ghost = EclipseFx.rift(world, pos, dir, roll, size, at - world.getServer().getTicks() + 4);
		RIFTS.add(rift);
	}

	private static void burst(Rift rift) {
		ServerWorld world = rift.world;
		rift.ghost.kill();
		EclipseFx.burst(world, rift.pos, (float) rift.radius);
		if (!rift.owner.isAlive() || rift.owner.getWorld() != world) {
			return;
		}
		for (LivingEntity target : PurgatorySkills.around(world, rift.owner, rift.pos.subtract(0.0, 1.0, 0.0), rift.radius)) {
			if (Math.abs(target.getBodyY(0.5) - rift.pos.y) > rift.radius + 1.0) {
				continue;
			}
			target.timeUntilRegen = 0;
			if (strike(world, rift.owner, rift.stack, target, 0.0F, rift.damage, 0) && target.isAlive()) {
				scorch(world, rift.owner, rift.stack, target, EclipseConfig.SCORCH_TICKS);
			}
		}
	}

	// ------------------------------------------------------------ 좌클릭: 백식 발도 일섬

	static void attack(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !usable(player) || TongsSkills.isHeld(player)
				|| EclipseFinale.isActive(player)) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.swingReadyAt || now < state.busyUntil) {
			return;
		}
		state.swingReadyAt = now + interval(player, state) - 1;
		state.hitAt = now + EclipseConfig.HIT_DELAY;
		state.swingStack = player.getMainHandStack();
		state.alt = !state.alt;
		state.drawnUntil = now + EclipseConfig.DRAWN_TICKS;
		refresh(player);
		send(player, state.alt ? EclipseAnim.DRAW_ALT : EclipseAnim.DRAW);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_ARMOR_EQUIP_CHAIN.value(), 0.9F, 1.6F);
	}

	static int interval(PlayerEntity player, State state) {
		return eclipsing(player) ? EclipseConfig.ECLIPSE_INTERVAL
				: Math.max(EclipseConfig.MIN_INTERVAL, EclipseConfig.INTERVAL - state.stacks / 3);
	}

	private static void draw(ServerWorld world, State state) {
		PlayerEntity player = state.player;
		ItemStack stack = state.swingStack;
		int now = world.getServer().getTicks();
		boolean flash = now < state.flashUntil;
		float mult = flash ? EclipseConfig.FLASH_DRAW_MULT : 1.0F;
		double range = EclipseConfig.DRAW_RANGE + (eclipsing(player) ? EclipseConfig.ECLIPSE_RANGE_BONUS : 0.0)
				+ (flash ? EclipseConfig.FLASH_DRAW_RANGE : 0.0);
		state.flashUntil = 0;
		Vec3d fwd = HarvestPhantoms.forward(player);
		Set<LivingEntity> targets = new LinkedHashSet<>(PurgatorySkills.lane(world, player, player.getPos(), fwd, range,
				EclipseConfig.DRAW_WIDTH));
		targets.addAll(ShearSkills.front(world, player, 3.6, 70.0));
		float roll = state.alt ? -0.22F : 0.22F;
		int rifts = 0;
		for (LivingEntity target : targets) {
			if (strike(world, player, stack, target, EclipseConfig.DRAW_DAMAGE * mult, EclipseConfig.DRAW_PIERCE * mult, 1)
					&& target.isAlive()) {
				scorch(world, player, stack, target, EclipseConfig.SCORCH_TICKS);
				Strikes.knockback(world, player, stack, target, 0.2, fwd.x, fwd.z);
				EclipseFx.cutSparks(world, target.getBoundingBox().getCenter());
			}
			if (rifts < 6) { // 벤 자리에 공간 균열이 남는다.
				placeRift(world, player, stack, target.getBoundingBox().getCenter(), fwd, roll + (rifts % 2 == 0 ? 0.3F : -0.3F),
						2.6F, now + EclipseConfig.RIFT_DELAY + rifts * 2, EclipseConfig.RIFT_DAMAGE * mult, EclipseConfig.RIFT_RADIUS);
				rifts++;
			}
		}
		Vec3d chest = player.getPos().add(0.0, 1.2, 0.0);
		if (rifts == 0) { // 허공을 베어도 균열은 남는다.
			for (double d : new double[] {range * 0.45, range * 0.9}) {
				placeRift(world, player, stack, chest.add(fwd.multiply(d)), fwd, roll, 2.4F, now + EclipseConfig.RIFT_DELAY + rifts * 2,
						EclipseConfig.RIFT_DAMAGE * mult, EclipseConfig.RIFT_RADIUS);
				rifts++;
			}
		}
		EclipseFx.drawTrail(world, chest, fwd, range, roll, EclipseConfig.DRAWN_TICKS, flash || eclipsing(player));
		ShearSkills.play(world, chest, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 1.5F);
		ShearSkills.play(world, chest, SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 0.6F, 1.8F);
		if (flash) {
			ShearSkills.play(world, chest, SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.9F, 1.8F);
		}
		DELAYED.add(new Delayed(now + EclipseConfig.DRAWN_TICKS - 4, () -> { // 납도: 칼집이 닫히는 소리
			if (player.isAlive() && player.getWorld() == world) {
				ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE.value(), 0.9F, 1.5F);
			}
		}));
		if (!targets.isEmpty()) {
			HitFeel.shake(player, flash ? 0.9F : 0.5F);
		}
	}

	// ------------------------------------------------------------ 우클릭: 코로나 호(弧) 참격

	/** 몸을 돌려 반달 궤적으로 공간을 가른다. 백은 코로나가 감도는 검은 검기 파동이 앞으로 뻗어 적을 밀어내고 눈을 멀게 한다. */
	static boolean arc(ServerWorld world, PlayerEntity player) {
		if (!usable(player) || EclipseFinale.isActive(player) || player.hasVehicle()) {
			return false;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		ItemStack stack = player.getMainHandStack();
		if (now < state.busyUntil || player.getItemCooldownManager().isCoolingDown(stack)) {
			return false;
		}
		player.getItemCooldownManager().set(stack, EclipseConfig.ARC_COOLDOWN);
		state.hitAt = -1;
		state.busyUntil = now + 6;
		state.drawnUntil = now + EclipseConfig.DRAWN_TICKS + 4;
		refresh(player);
		Wave wave = new Wave();
		wave.owner = player;
		wave.world = world;
		wave.stack = stack;
		wave.dir = HarvestPhantoms.forward(player);
		wave.origin = player.getPos();
		wave.mult = eclipsing(player) ? EclipseConfig.ECLIPSE_MULT : 1.0F;
		wave.ghost = EclipseFx.wave(world, wave.origin.add(0.0, 1.1, 0.0), wave.dir, EclipseConfig.ARC_TICKS + 4);
		WAVES.add(wave);
		send(player, EclipseAnim.ARC);
		EclipseFx.arcSpin(world, player);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_3, 1.0F, 1.4F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2F, 0.7F);
		return true;
	}

	private static boolean waveTick(Wave wave) {
		PlayerEntity owner = wave.owner;
		ServerWorld world = wave.world;
		if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != world) {
			wave.ghost.kill();
			return false;
		}
		int age = ++wave.age;
		double t = Math.min(1.0, age / (double) EclipseConfig.ARC_TICKS);
		double reach = EclipseConfig.ARC_RANGE * (1.0 - Math.pow(1.0 - t, 2.0));
		Vec3d front = wave.origin.add(wave.dir.multiply(reach));
		wave.ghost.pos = front.add(0.0, 1.1, 0.0);
		for (LivingEntity target : PurgatorySkills.lane(world, owner, wave.origin, wave.dir, reach, EclipseConfig.ARC_HALF_WIDTH)) {
			if (!wave.hit.add(target.getUuid())) {
				continue;
			}
			if (strike(world, owner, wave.stack, target, EclipseConfig.ARC_DAMAGE * wave.mult, EclipseConfig.ARC_PIERCE * wave.mult, 1)
					&& target.isAlive()) {
				scorch(world, owner, wave.stack, target, EclipseConfig.SCORCH_TICKS);
				if (foe(owner, target)) {
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, EclipseConfig.ARC_BLIND, 0, false, true, true));
				}
				target.setVelocity(wave.dir.x * EclipseConfig.ARC_PUSH, 0.25, wave.dir.z * EclipseConfig.ARC_PUSH);
				target.velocityModified = true;
				EclipseFx.cutSparks(world, target.getBoundingBox().getCenter());
			}
		}
		EclipseFx.waveEdge(world, front.add(0.0, 1.1, 0.0), wave.dir, EclipseConfig.ARC_HALF_WIDTH);
		if (age >= EclipseConfig.ARC_TICKS) {
			wave.ghost.kill();
			return false;
		}
		return true;
	}

	// ------------------------------------------------------------ 전용 키 스킬 5개 (전설 무기 공용 키 슬롯)

	static void skill(PlayerEntity player, int index) {
		if (index == FINISH) {
			EclipseFinale.tryStart(player);
			return;
		}
		if (index < 0 || index > DESCENT || !(player.getWorld() instanceof ServerWorld world) || !usable(player)
				|| EclipseFinale.isActive(player) || TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		State state = state(player);
		int now = world.getServer().getTicks();
		if (now < state.busyUntil) {
			return;
		}
		int left = state.ready[index] - now;
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.eclipse_wait",
					Text.translatable("skill.fryingpan.eclipse_" + NAMES[index]), (left + 19) / 20).formatted(Formatting.GRAY), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		boolean done = switch (index) {
			case FLASH -> flash(world, player, state, stack);
			case LEAP -> leap(world, player, state, stack);
			case VEIL -> veil(world, player, state, stack);
			case LID -> lid(world, player, state, stack);
			default -> descent(world, player, state, stack);
		};
		if (!done) {
			return;
		}
		state.ready[index] = now + EclipseConfig.COOLDOWN[index];
		state.dirty = true;
		refresh(player);
	}

	/** Z 직시의 섬광: 앞으로 백은 코로나 섬광 파동을 터뜨려 마주 본 적의 시야를 하얗게 태우고, 다음 발도를 크게 강화한다. */
	private static boolean flash(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + 6;
		state.flashUntil = now + EclipseConfig.FLASH_EMPOWER;
		state.lightUntil = Math.max(state.lightUntil, now + EclipseConfig.FLASH_LIGHT);
		send(player, EclipseAnim.FLASH);
		Vec3d eye = player.getEyePos();
		int hits = 0;
		for (LivingEntity target : ShearSkills.front(world, player, EclipseConfig.FLASH_RANGE, EclipseConfig.FLASH_ANGLE)) {
			boolean facing = facing(target, eye);
			target.timeUntilRegen = 0;
			if (strike(world, player, stack, target, 0.0F, EclipseConfig.FLASH_PIERCE * (facing ? 1.5F : 1.0F), 1) && target.isAlive()) {
				scorch(world, player, stack, target, EclipseConfig.SCORCH_TICKS);
				if (foe(player, target)) {
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS,
							facing ? EclipseConfig.FLASH_BLIND : EclipseConfig.FLASH_BLIND / 2, 0, false, true, true));
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, EclipseConfig.FLASH_BLIND, 0, false, false, true));
				}
				hits++;
			}
		}
		EclipseFx.flash(world, player, EclipseConfig.FLASH_RANGE);
		ShearSkills.play(world, eye, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.2F, 1.8F);
		ShearSkills.play(world, eye, SoundEvents.ITEM_TRIDENT_THUNDER.value(), 0.5F, 1.9F);
		HitFeel.shake(player, hits > 0 ? 0.6F : 0.3F);
		return true;
	}

	/** 대상이 시전자 쪽(일식)을 바라보고 있는가 */
	private static boolean facing(LivingEntity target, Vec3d at) {
		Vec3d to = at.subtract(target.getEyePos());
		if (to.lengthSquared() < 1.0E-4) {
			return true;
		}
		return target.getRotationVec(1.0F).dotProduct(to.normalize()) >= EclipseConfig.GAZE_FACING;
	}

	/** X 백야를 가르는 도약 발도: 앞으로 순식간에 도약하며 연속 균열을 긋고, 착지 직후 균열이 시차를 두고 터진다. */
	private static boolean leap(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		Leap leap = new Leap();
		leap.owner = player;
		leap.world = world;
		leap.stack = stack;
		leap.dir = HarvestPhantoms.forward(player);
		leap.last = player.getPos();
		leap.start = world.getServer().getTicks();
		leap.mult = eclipsing(player) ? EclipseConfig.ECLIPSE_MULT : 1.0F;
		LEAPS.put(player.getUuid(), leap);
		state.busyUntil = leap.start + EclipseConfig.LEAP_TICKS + 4;
		state.drawnUntil = leap.start + EclipseConfig.LEAP_TICKS + EclipseConfig.DRAWN_TICKS;
		refresh(player);
		send(player, EclipseAnim.LEAP);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_2, 1.1F, 1.3F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_BREEZE_JUMP, 0.9F, 1.1F);
		return true;
	}

	private static boolean leapTick(Leap leap) {
		PlayerEntity owner = leap.owner;
		ServerWorld world = leap.world;
		if (owner.isRemoved() || !owner.isAlive() || owner.getWorld() != world) {
			return false;
		}
		int age = ++leap.age;
		Vec3d v = owner.getVelocity();
		double up = age <= 2 ? EclipseConfig.LEAP_RISE : v.y;
		owner.setVelocity(leap.dir.x * EclipseConfig.LEAP_SPEED, up, leap.dir.z * EclipseConfig.LEAP_SPEED);
		owner.velocityModified = true;
		owner.fallDistance = 0.0F;
		Vec3d now = owner.getPos();
		Vec3d span = now.subtract(leap.last);
		double length = Math.max(2.2, span.length() + 1.6);
		for (LivingEntity target : PurgatorySkills.lane(world, owner, leap.last.subtract(leap.dir.multiply(0.8)), leap.dir, length,
				EclipseConfig.LEAP_WIDTH)) {
			if (!leap.hit.add(target.getUuid())) {
				continue;
			}
			if (strike(world, owner, leap.stack, target, EclipseConfig.LEAP_DAMAGE * leap.mult, EclipseConfig.LEAP_PIERCE * leap.mult, 1)
					&& target.isAlive()) {
				scorch(world, owner, leap.stack, target, EclipseConfig.SCORCH_TICKS);
				EclipseFx.cutSparks(world, target.getBoundingBox().getCenter());
			}
		}
		if (age % 2 == 0 && age <= EclipseConfig.LEAP_TICKS) { // 지나간 길에 균열이 연달아 남는다.
			int burstAt = leap.start + EclipseConfig.LEAP_TICKS + EclipseConfig.LEAP_BURST_DELAY + leap.rifts * 3;
			placeRift(world, owner, leap.stack, now.add(0.0, 1.1, 0.0), leap.dir, (leap.rifts % 2 == 0 ? 1.0F : -1.0F) * 1.2F, 3.0F,
					burstAt, EclipseConfig.LEAP_BURST * leap.mult, EclipseConfig.RIFT_RADIUS + 0.4);
			leap.rifts++;
		}
		leap.last = now;
		if (age <= EclipseConfig.LEAP_TICKS) {
			EclipseFx.leapTrail(world, now, leap.dir);
			return true;
		}
		owner.setVelocity(leap.dir.x * 0.1, v.y, leap.dir.z * 0.1);
		owner.velocityModified = true;
		owner.fallDistance = 0.0F;
		HitFeel.shake(owner, leap.hit.isEmpty() ? 0.3F : 0.9F);
		return false;
	}

	/** V 코로나의 열기 장막: 둘레에 백은·황금 코로나 결계를 펼쳐 주변을 밝히고, 다가오는 적을 태우며 투사체를 소각한다. */
	private static boolean veil(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + 6;
		state.veilUntil = now + EclipseConfig.VEIL_TICKS;
		state.lightUntil = Math.max(state.lightUntil, state.veilUntil);
		send(player, EclipseAnim.VEIL);
		EclipseFx.veil(world, player, EclipseConfig.VEIL_RADIUS, EclipseConfig.VEIL_TICKS);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, 1.0F, 1.3F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_FIRECHARGE_USE, 1.0F, 0.6F);
		return true;
	}

	private static void veilPulse(ServerWorld world, PlayerEntity player, State state) {
		Vec3d center = player.getPos();
		ItemStack stack = player.getMainHandStack();
		for (LivingEntity target : PurgatorySkills.around(world, player, center, EclipseConfig.VEIL_RADIUS)) {
			target.timeUntilRegen = 0;
			if (strike(world, player, stack, target, 0.0F, EclipseConfig.VEIL_PIERCE, 0) && target.isAlive()) {
				scorch(world, player, stack, target, EclipseConfig.SCORCH_TICKS);
				if (foe(player, target)) {
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 80, 0, false, true, true));
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 0, false, true, true));
				}
			}
		}
		Box box = new Box(center.x - EclipseConfig.VEIL_RADIUS, center.y - 1.0, center.z - EclipseConfig.VEIL_RADIUS,
				center.x + EclipseConfig.VEIL_RADIUS, center.y + 4.0, center.z + EclipseConfig.VEIL_RADIUS);
		for (ProjectileEntity projectile : world.getEntitiesByClass(ProjectileEntity.class, box, p -> p.getOwner() != player)) {
			EclipseFx.incinerate(world, projectile.getPos());
			projectile.discard();
		}
		EclipseFx.veilPulse(world, center, EclipseConfig.VEIL_RADIUS);
	}

	/** G 검은 솥뚜껑의 낙하: 지정한 곳에 거대한 칠흑 원반과 코로나가 내려앉아 적을 짓누르고, 방어력을 깎고 태운다. */
	private static boolean lid(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		List<LivingEntity> sight = sight(world, player, EclipseConfig.LID_RANGE, 12.0);
		Vec3d center = sight.isEmpty()
				? player.getPos().add(HarvestPhantoms.forward(player).multiply(EclipseConfig.LID_DISTANCE))
				: sight.get(0).getPos();
		state.busyUntil = now + 8;
		send(player, EclipseAnim.LID);
		EclipseFx.lid(world, center, EclipseConfig.LID_RADIUS, EclipseConfig.LID_FALL);
		ShearSkills.play(world, center, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.2F, 0.6F);
		float mult = eclipsing(player) ? EclipseConfig.ECLIPSE_MULT : 1.0F;
		DELAYED.add(new Delayed(now + EclipseConfig.LID_FALL, () -> {
			if (!player.isAlive() || player.getWorld() != world) {
				return;
			}
			for (LivingEntity target : PurgatorySkills.around(world, player, center, EclipseConfig.LID_RADIUS)) {
				target.timeUntilRegen = 0;
				if (strike(world, player, stack, target, EclipseConfig.LID_DAMAGE * mult, EclipseConfig.LID_PIERCE * mult, 1)
						&& target.isAlive()) {
					scorch(world, player, stack, target, EclipseConfig.SCORCH_TICKS);
					Tenderize.add(world, target, EclipseConfig.LID_ARMOR, EclipseConfig.LID_ARMOR_TICKS);
					target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, EclipseConfig.LID_SLOW, 3, false, true, true));
					Vec3d v = target.getVelocity();
					target.setVelocity(v.x * 0.2, -1.2, v.z * 0.2);
					target.velocityModified = true;
				}
			}
			EclipseFx.lidImpact(world, center, EclipseConfig.LID_RADIUS);
			LegendFx.slam(world, center, 1.0F);
			HitFeel.shake(player, 1.0F);
		}));
		return true;
	}

	/** B 개기일식 강림: 밤이면 아침으로 바꾸고 하늘의 실제 태양을 개기일식으로 바꾼다. 동굴·지하까지 밝아지고, 일식을 직시한 적은 눈이 멀고 탄다. */
	private static boolean descent(ServerWorld world, PlayerEntity player, State state, ItemStack stack) {
		int now = world.getServer().getTicks();
		state.busyUntil = now + 10;
		int ticks = EclipseConfig.ECLIPSE_TICKS + EclipseConfig.LONG_ECLIPSE * KitchenEnchants.level(stack, KitchenEnchants.LONG_ECLIPSE);
		startEclipse(world, player, ticks, 160);
		addStacks(player, stack, 3);
		send(player, EclipseAnim.DESCENT);
		EclipseFx.descent(world, player, ticks);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.4F, 0.6F);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_BELL_RESONATE, 1.2F, 0.7F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_THUNDER.value(), 0.8F, 0.6F);
		HitFeel.shake(player, 1.0F);
		player.sendMessage(Text.translatable("message.fryingpan.eclipse_descent").formatted(Formatting.GOLD, Formatting.BOLD), true);
		return true;
	}

	// ------------------------------------------------------------ 개기일식: 강제 아침, 하늘의 태양 교체, 광원, 직시 작열

	/** 개기일식을 시작하거나 늘린다. scale 은 하늘 태양의 크기(100 = 보통). */
	static void startEclipse(ServerWorld world, PlayerEntity player, int ticks, int scale) {
		State state = state(player);
		int now = world.getServer().getTicks();
		state.eclipseUntil = Math.max(state.eclipseUntil, now + ticks);
		state.lightUntil = Math.max(state.lightUntil, state.eclipseUntil);
		state.dirty = true;
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 260, 0, true, false, false));
		forceMorning(world);
		EclipseSky.broadcast(world, state.eclipseUntil - now, scale);
		refresh(player);
	}

	/** 오버월드가 밤·저녁·새벽이면 곧바로 해가 높이 뜬 아침으로 돌린다. (동굴 속이어도 같다) */
	static void forceMorning(ServerWorld world) {
		if (world.getRegistryKey() != World.OVERWORLD) {
			return;
		}
		long time = world.getTimeOfDay();
		long day = Math.floorDiv(time, 24000L);
		long t = Math.floorMod(time, 24000L);
		if (t >= 11800L || t < 1500L) {
			world.setTimeOfDay((t >= 11800L ? day + 1 : day) * 24000L + 3000L);
		}
	}

	/** 일식을 직시하거나 백열 범위 안에 든 적: 눈이 멀고 작열한다. */
	private static void gaze(ServerWorld world, PlayerEntity player) {
		Vec3d eye = player.getEyePos();
		ItemStack stack = player.getMainHandStack();
		for (LivingEntity target : PurgatorySkills.around(world, player, player.getPos(), EclipseConfig.GAZE_RANGE)) {
			if (!foe(player, target)) {
				continue;
			}
			boolean near = target.squaredDistanceTo(player) <= EclipseConfig.AURA_RADIUS * EclipseConfig.AURA_RADIUS;
			if (!near && !(target.canSee(player) && facing(target, eye))) {
				continue;
			}
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, EclipseConfig.GAZE_BLIND, 0, false, true, true));
			scorch(world, player, stack, target, EclipseConfig.SCORCH_TICKS);
			EclipseFx.gazeBurn(world, target);
		}
	}

	/** 시전자는 개기일식의 눈부심과 시야 교란에 완전히 면역이며, 환하고 선명한 시야를 유지한다. */
	private static void protect(PlayerEntity player, int now) {
		player.removeStatusEffect(StatusEffects.BLINDNESS);
		player.removeStatusEffect(StatusEffects.DARKNESS);
		player.removeStatusEffect(StatusEffects.NAUSEA);
		if (now % 20 == 0) {
			player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 260, 0, true, false, false));
		}
	}

	// ------------------------------------------------------------ 겉모습

	static int lookOf(PlayerEntity player, ItemStack stack) {
		if (player.getServer() == null || player.getMainHandStack() != stack) {
			return EclipseItem.SHEATHED;
		}
		if (EclipseFinale.isActive(player) || eclipsing(player)) {
			return EclipseItem.BLAZING;
		}
		State state = STATES.get(player.getUuid());
		return state != null && state.player == player && now(player) < state.drawnUntil ? EclipseItem.DRAWN : EclipseItem.SHEATHED;
	}

	static void refresh(PlayerEntity player) {
		ItemStack held = player.getMainHandStack();
		if (held.isOf(FryingPanMod.ECLIPSE_CLEAVER)) {
			EclipseItem.setLook(held, lookOf(player, held));
		}
	}

	// ------------------------------------------------------------ 시험과 정리

	public static String zones() {
		return SCORCHES.size() + " scorches " + RIFTS.size() + " rifts " + DELAYED.size() + " delayed " + EclipseLights.count() + " lights";
	}

	public static int lights(PlayerEntity player) {
		return EclipseLights.count(player);
	}

	static void clear() {
		SCORCHES.clear();
		LEAPS.clear();
		DELAYED.clear();
		RIFTS.forEach(rift -> rift.ghost.kill());
		RIFTS.clear();
		WAVES.forEach(wave -> wave.ghost.kill());
		WAVES.clear();
		EclipseLights.clearAll();
		STATES.values().forEach(state -> {
			state.hitAt = -1;
			state.busyUntil = 0;
			state.flashUntil = 0;
			state.veilUntil = 0;
			state.eclipseUntil = 0;
			state.lightUntil = 0;
			state.drawnUntil = 0;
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
		for (Rift rift : List.copyOf(RIFTS)) {
			if (now >= rift.at) {
				RIFTS.remove(rift);
				burst(rift);
			}
		}
		for (Wave wave : List.copyOf(WAVES)) {
			if (!waveTick(wave)) {
				WAVES.remove(wave);
			}
		}
		for (Leap leap : List.copyOf(LEAPS.values())) {
			if (!leapTick(leap)) {
				LEAPS.remove(leap.owner.getUuid(), leap);
			}
		}
		for (State state : List.copyOf(STATES.values())) {
			PlayerEntity player = state.player;
			if (player.isRemoved() || !player.isAlive() || !(player.getWorld() instanceof ServerWorld world)) {
				STATES.remove(player.getUuid(), state);
				EclipseLights.clear(player);
				if (state.eclipseUntil > now && player.getWorld() instanceof ServerWorld old) {
					EclipseSky.broadcast(old, 0, 100);
				}
				toSelf(player, new EclipseStatePayload(0, EclipseConfig.MAX_STACK, 0, 0, List.of(0, 0, 0, 0, 0, 0)));
				continue;
			}
			boolean held = usable(player);
			if (held && !state.wasHeld) {
				state.dirty = true;
			}
			state.wasHeld = held;
			if (state.stacks > 0 && now >= state.nextDecay) {
				state.stacks--;
				state.nextDecay = now + EclipseConfig.STACK_DECAY;
				state.dirty = true;
			}
			if (state.hitAt >= 0 && now >= state.hitAt) {
				state.hitAt = -1;
				if (held && player.getMainHandStack() == state.swingStack) {
					draw(world, state);
				}
			}
			if (state.drawnUntil > 0 && now == state.drawnUntil) {
				refresh(player);
			}
			boolean eclipse = now < state.eclipseUntil;
			if (eclipse) {
				protect(player, now);
				if (now % EclipseConfig.GAZE_EVERY == 0) {
					gaze(world, player);
				}
				if (now % 4 == 0) {
					EclipseFx.radiance(world, player, now);
				}
			} else if (state.eclipseUntil > 0) { // 일식이 걷혔다.
				state.eclipseUntil = 0;
				state.dirty = true;
				EclipseSky.broadcast(world, 0, 100);
				refresh(player);
			}
			if (now < state.veilUntil) {
				if ((state.veilUntil - now) % EclipseConfig.VEIL_EVERY == 0) {
					veilPulse(world, player, state);
				}
			}
			if (now < state.lightUntil) {
				if (now % 5 == 0) {
					EclipseLights.follow(world, player, EclipseConfig.LIGHT_RADIUS);
				}
			} else if (state.lightUntil > 0) {
				state.lightUntil = 0;
				EclipseLights.clear(player);
			}
			if (state.flashUntil > 0 && now == state.flashUntil) {
				state.dirty = true;
			}
			if (state.dirty && held) {
				state.dirty = false;
				List<Integer> cooldowns = new ArrayList<>();
				for (int i = 0; i < 5; i++) {
					cooldowns.add(Math.max(0, state.ready[i] - now));
				}
				cooldowns.add(SkillCooldowns.remaining(player, FryingPanMod.ECLIPSE_CLEAVER));
				toSelf(player, new EclipseStatePayload(state.stacks, maxStacks(player.getMainHandStack()),
						Math.max(0, state.eclipseUntil - now), Math.max(0, state.flashUntil - now), cooldowns));
			}
		}
		for (Scorch scorch : List.copyOf(SCORCHES.values())) {
			LivingEntity target = scorch.target;
			if (target.isRemoved() || !target.isAlive() || !(target.getWorld() instanceof ServerWorld world) || scorch.until <= now) {
				SCORCHES.remove(target.getUuid(), scorch);
				continue;
			}
			if (now >= scorch.next) { // 백열 작열: 방어구를 무시한다.
				scorch.next = now + EclipseConfig.SCORCH_EVERY;
				float base = EclipseConfig.SCORCH_DAMAGE + EclipseConfig.SCORCH_BONUS * KitchenEnchants.level(scorch.stack, KitchenEnchants.SEARING_GAZE);
				float amount = base * (1.0F + EclipseConfig.STACK_SCORCH * stacks(scorch.owner));
				ShearSkills.pierce(world, scorch.owner, target, ECLIPSE_DAMAGE, amount);
				EclipseFx.scorchTick(world, target);
				if (!target.isAlive()) {
					EclipseFx.ash(world, target.getBoundingBox().getCenter(), 1.0F);
				}
			}
		}
	}

	static void send(PlayerEntity player, int anim) {
		CustomPayload payload = new EclipseAnimPayload(player.getId(), anim);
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
